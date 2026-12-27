package xyz.x91m0n.oxsong.domain.search

import xyz.x91m0n.oxsong.data.db.TrackEntity
import kotlin.math.abs

data class SearchMatch(
    val track: TrackEntity,
    val score: Int,
    val lyricSnippet: String? = null,
    val matchBadge: String? = null
)

object SmartSearchEngine {
    private val TIMESTAMP_REGEX = Regex("""\[(?:\d{1,3}:\d{2}(?:[.:]\d{1,3})?|[a-zA-Z]{2,12}:[^\]]*)]""")
    private val WORD_TAG_REGEX = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")
    private val WORD_SPLIT_REGEX = Regex("""[^\p{L}\p{N}]+""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    private const val EN_LAYOUT = "qwertyuiop[]asdfghjkl;'zxcvbnm,./`"
    private const val RU_LAYOUT = "йцукенгшщзхъфывапролджэячсмитьбю.ё"

    private val EN_TO_RU = EN_LAYOUT.indices.associate { EN_LAYOUT[it] to RU_LAYOUT[it] }
    private val RU_TO_EN = RU_LAYOUT.indices.associate { RU_LAYOUT[it] to EN_LAYOUT[it] }

    fun search(tracks: List<TrackEntity>, rawQuery: String): List<SearchMatch> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) {
            return tracks.map { SearchMatch(track = it, score = 0) }
        }

        val flipped = flipKeyboardLayout(q)
        val queries = if (flipped != q && flipped.isNotBlank()) listOf(q, flipped) else listOf(q)
        val queryTokens = q.split(WORD_SPLIT_REGEX).filter { it.length >= 2 }

        val matches = ArrayList<SearchMatch>()
        for (track in tracks) {
            val match = scoreTrack(track, queries, queryTokens)
            if (match != null) {
                matches += match
            }
        }

        matches.sortWith(
            compareByDescending<SearchMatch> { it.score }
                .thenByDescending { it.track.playCount }
                .thenBy { it.track.title.lowercase() }
        )
        return matches
    }

    private fun scoreTrack(
        track: TrackEntity,
        queries: List<String>,
        queryTokens: List<String>
    ): SearchMatch? {
        val title = track.title.lowercase()
        val artist = track.artist.lowercase()
        val album = track.album.lowercase()
        val codec = track.codecLabel.lowercase()
        val fileName = track.fileName.lowercase()

        var bestScore = 0
        var badge: String? = null
        var snippet: String? = null

        for (qi in queries.indices) {
            val q = queries[qi]
            val layoutPenalty = if (qi == 0) 0 else 12

            when {
                title == q -> {
                    val s = 1000 - layoutPenalty
                    if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
                }
                title.startsWith(q) -> {
                    val s = 860 - layoutPenalty
                    if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
                }
                title.contains(q) -> {
                    val s = 740 - layoutPenalty
                    if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
                }
            }

            when {
                artist == q -> {
                    val s = 920 - layoutPenalty
                    if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
                }
                artist.startsWith(q) -> {
                    val s = 790 - layoutPenalty
                    if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
                }
                artist.contains(q) -> {
                    val s = 680 - layoutPenalty
                    if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
                }
            }

            if (album.contains(q)) {
                val s = (if (album.startsWith(q)) 600 else 520) - layoutPenalty
                if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
            }

            if (codec == q || (q.length >= 3 && codec.contains(q))) {
                val s = 460 - layoutPenalty
                if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else track.codecLabel }
            }

            if (q.length >= 3 && fileName.contains(q)) {
                val s = 410 - layoutPenalty
                if (s > bestScore) { bestScore = s; badge = if (qi > 0) "Раскладка" else null }
            }
        }

        // Lyrics search inside cached/embedded .lrc
        val rawLyrics = track.embeddedLyrics
        if (!rawLyrics.isNullOrBlank() && queries.any { it.length >= 2 }) {
            val found = findLyricSnippet(rawLyrics, queries)
            if (found != null) {
                val lyricScore = if (bestScore == 0) 480 else bestScore + 35
                if (bestScore == 0) {
                    bestScore = lyricScore
                    badge = "Текст"
                } else if (badge == null) {
                    badge = "Текст"
                }
                snippet = found
            }
        }

        // Typo tolerance (Levenshtein) on metadata words when no strong match yet
        if (bestScore == 0 && queries.any { it.length >= 4 }) {
            val metaWords = buildList {
                addAll(title.split(WORD_SPLIT_REGEX))
                addAll(artist.split(WORD_SPLIT_REGEX))
                addAll(album.split(WORD_SPLIT_REGEX))
            }.filter { it.length >= 3 }

            for (qi in queries.indices) {
                val q = queries[qi]
                if (q.contains(' ') || q.length < 4) continue
                val maxDist = if (q.length <= 5) 1 else 2
                var closest = Int.MAX_VALUE
                for (w in metaWords) {
                    if (abs(w.length - q.length) > maxDist) continue
                    val d = levenshtein(q, w, maxDist)
                    if (d in 1..maxDist && d < closest) {
                        closest = d
                    }
                }
                if (closest <= maxDist) {
                    val s = (340 - closest * 45) - (if (qi == 0) 0 else 10)
                    if (s > bestScore) {
                        bestScore = s
                        badge = if (qi > 0) "Раскладка" else "Похоже"
                    }
                }
            }
        }

        // Multi-token fallback for titles/artists like "korn blind"
        if (bestScore == 0 && queryTokens.size >= 2) {
            val combined = "$title $artist $album"
            if (queryTokens.all { tok -> combined.contains(tok) || combined.contains(flipKeyboardLayout(tok)) }) {
                bestScore = 510
                badge = null
            }
        }

        return if (bestScore > 0) {
            SearchMatch(
                track = track,
                score = bestScore,
                lyricSnippet = snippet,
                matchBadge = badge
            )
        } else null
    }

    internal fun findLyricSnippet(rawLyrics: String, queries: List<String>): String? {
        val lines = rawLyrics.lineSequence()
        for (rawLine in lines) {
            val clean = stripLyricTags(rawLine)
            if (clean.length < 2) continue
            val lower = clean.lowercase()
            for (q in queries) {
                if (q.length < 2) continue
                val idx = lower.indexOf(q)
                if (idx >= 0) {
                    return trimAroundMatch(clean, idx, q.length)
                }
            }
        }
        return null
    }

    fun stripLyricTags(line: String): String {
        return line
            .replace(TIMESTAMP_REGEX, " ")
            .replace(WORD_TAG_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun trimAroundMatch(text: String, matchStart: Int, matchLen: Int, maxLen: Int = 72): String {
        if (text.length <= maxLen) return text
        val contextBefore = ((maxLen - matchLen) / 2).coerceAtLeast(10)
        val start = (matchStart - contextBefore).coerceAtLeast(0)
        val end = (start + maxLen).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return prefix + text.substring(start, end).trim() + suffix
    }

    fun flipKeyboardLayout(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val lower = ch.lowercaseChar()
            val mapped = EN_TO_RU[lower] ?: RU_TO_EN[lower]
            sb.append(
                when {
                    mapped == null -> ch
                    ch.isUpperCase() -> mapped.uppercaseChar()
                    else -> mapped
                }
            )
        }
        return sb.toString()
    }

    internal fun levenshtein(a: String, b: String, maxDistance: Int = 2): Int {
        if (a == b) return 0
        if (abs(a.length - b.length) > maxDistance) return maxDistance + 1
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            var rowMin = curr[0]
            val ai = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ai == b[j - 1]) 0 else 1
                val v = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
                curr[j] = v
                if (v < rowMin) rowMin = v
            }
            if (rowMin > maxDistance) return maxDistance + 1
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
