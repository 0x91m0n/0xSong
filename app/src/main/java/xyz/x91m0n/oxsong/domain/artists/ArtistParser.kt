package xyz.x91m0n.oxsong.domain.artists

import xyz.x91m0n.oxsong.data.db.TrackEntity

data class ArtistGroup(
    val key: String,
    val displayName: String,
    val tracks: List<TrackEntity>,
    val soloTracks: List<TrackEntity>,
    val collabTracks: List<TrackEntity>
)

/**
 * Comprehensive multi-artist parser handling Russian and international collaboration formats
 * while protecting legitimate multi-word band names (e.g., "AC/DC", "Tyler, The Creator",
 * "Король и Шут", "Above & Beyond").
 */
object ArtistParser {

    private val PROTECTED_NAMES: List<String> = listOf(
        "Tyler, The Creator",
        "Earth, Wind & Fire",
        "Crosby, Stills & Nash",
        "Bob Marley & The Wailers",
        "Nick Cave & The Bad Seeds",
        "Tom Petty and the Heartbreakers",
        "Huey Lewis & The News",
        "Florence + The Machine",
        "Florence and the Machine",
        "Of Monsters and Men",
        "Belle and Sebastian",
        "Angus & Julia Stone",
        "Simon & Garfunkel",
        "Above & Beyond",
        "Chase & Status",
        "Mumford & Sons",
        "Hall & Oates",
        "Tegan and Sara",
        "Brooks & Dunn",
        "Guns N' Roses",
        "Dead Can Dance",
        "She & Him",
        "Король и Шут",
        "Маша и Медведи",
        "Иван да Марья",
        "AC/DC"
    ).sortedByDescending { it.length }

    private val PROTECTED_REGEXES: List<Pair<Regex, String>> = PROTECTED_NAMES.mapIndexed { idx, name ->
        val pattern = Regex("(?<!\\p{L})" + Regex.escape(name) + "(?!\\p{L})", RegexOption.IGNORE_CASE)
        pattern to "__OX_PROT_${idx}__"
    }

    private val TOKEN_RESTORE_REGEX = Regex("__OX_PROT_(\\d+)__")

    // Split across collaboration delimiters without breaking unspaced slashes like AC/DC.
    private val SPLIT_REGEX = Regex(
        """(?i)\s*(?:;|\||\\|\s+/\s+|&|＆|,|\bfeat\.|\bfeat\b|\bft\.|\bft\b|\bfeaturing\b|при\s+уч\.|при\s+участии|совм\.\s*с|совместно\s+с|\bwith\b|\bw/|\s+[x×х]\s+|\s+vs\.\s+|\s+vs\s+|\s+\+\s+|\s+and\s+)\s*|(?<!\p{L})уч\.\s*"""
    )

    // Bracketed featuring block inside track title: e.g. "(feat. Монеточка)", "[ft. B, C]", "(при уч. X)"
    private val TITLE_FEAT_BRACKET_REGEX = Regex(
        """(?i)[\(\[](?:feat\.?|ft\.?|featuring|при\s+уч\.?|при\s+участии|совм\.\s*с|with|w/)\s+([^\)\]]+)[\)\]]"""
    )

    // Trailing unbracketed featuring block inside title: e.g. "Track Name feat. Artist B"
    private val TITLE_FEAT_TAIL_REGEX = Regex(
        """(?i)\s+(?:feat\.|ft\.|featuring|при\s+уч\.|при\s+участии)\s+([^\(\[\]]+)"""
    )

    private val NON_ARTIST_TAIL_REGEX = Regex(
        """(?i)\s*(?:remix|rework|flip|edit|vip|version|ver\.?|live|acoustic|instrumental|sped\s*up|slowed|reverb|prod\.?\s*(?:by)?.*|original\s+mix|radio\s+edit|official\s+audio|official\s+video|extended.*)$"""
    )

    private val PLACEHOLDERS = setOf(
        "",
        "<unknown>",
        "unknown",
        "unknown artist",
        "неизвестный артист",
        "неизвестный исполнитель",
        "various artists",
        "va"
    )

    fun normalizeKey(name: String): String = name.trim().lowercase()

    fun primaryArtist(rawArtist: String): String {
        return parseArtists(rawArtist, rawTitle = null).firstOrNull() ?: "Неизвестный артист"
    }

    fun parseArtists(rawArtist: String, rawTitle: String? = null): List<String> {
        val collected = ArrayList<String>(4)
        collected += splitArtistField(rawArtist)

        if (!rawTitle.isNullOrBlank()) {
            extractFeaturedFromTitle(rawTitle).forEach { featured ->
                collected += splitArtistField(featured)
            }
        }

        val cleaned = collected
            .map { cleanArtistToken(it) }
            .filter { it.isNotBlank() }

        val nonPlaceholders = cleaned.filterNot { it.lowercase() in PLACEHOLDERS }
        val finalSource = if (nonPlaceholders.isNotEmpty()) nonPlaceholders else cleaned.filterNot {
            val l = it.lowercase()
            l.isBlank() || l == "<unknown>" || l == "unknown" || l == "unknown artist"
        }

        val seen = LinkedHashMap<String, String>()
        for (name in finalSource) {
            val key = normalizeKey(name)
            if (key.isNotBlank() && key !in seen) {
                seen[key] = name
            }
        }
        return if (seen.isEmpty()) listOf("Неизвестный артист") else seen.values.toList()
    }

    fun groupTracksByArtist(tracks: List<TrackEntity>): List<ArtistGroup> {
        if (tracks.isEmpty()) return emptyList()

        val displayCounts = HashMap<String, HashMap<String, Int>>()
        val allByKey = HashMap<String, LinkedHashMap<Long, TrackEntity>>()
        val soloByKey = HashMap<String, LinkedHashMap<Long, TrackEntity>>()
        val collabByKey = HashMap<String, LinkedHashMap<Long, TrackEntity>>()

        for (track in tracks) {
            val parsed = parseArtists(track.artist, track.title)
            val isCollab = parsed.size > 1
            for (name in parsed) {
                val key = normalizeKey(name)
                val variants = displayCounts.getOrPut(key) { HashMap() }
                variants[name] = (variants[name] ?: 0) + 1

                allByKey.getOrPut(key) { LinkedHashMap() }[track.id] = track
                if (isCollab) {
                    collabByKey.getOrPut(key) { LinkedHashMap() }[track.id] = track
                } else {
                    soloByKey.getOrPut(key) { LinkedHashMap() }[track.id] = track
                }
            }
        }

        return allByKey.entries.map { (key, trackMap) ->
            val variants = displayCounts[key].orEmpty()
            val bestDisplay = variants.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.value }
                        .thenByDescending { it.key.any { ch -> ch.isUpperCase() } }
                        .thenBy { it.key }
                )
                .firstOrNull()?.key ?: key

            val allSorted = trackMap.values.sortedByDescending { it.dateAddedSec }
            val soloSorted = soloByKey[key]?.values?.sortedByDescending { it.dateAddedSec }.orEmpty()
            val collabSorted = collabByKey[key]?.values?.sortedByDescending { it.dateAddedSec }.orEmpty()

            ArtistGroup(
                key = key,
                displayName = bestDisplay,
                tracks = allSorted,
                soloTracks = soloSorted,
                collabTracks = collabSorted
            )
        }.sortedWith(
            compareByDescending<ArtistGroup> { it.tracks.size }
                .thenBy { it.displayName.lowercase() }
        )
    }

    private fun splitArtistField(input: String): List<String> {
        if (input.isBlank()) return emptyList()
        var work = input.trim()

        // Unwrap surrounding parentheses/brackets around featuring tags like "(feat. B)"
        work = work.replace(Regex("""(?i)[\(\[]((?:feat\.?|ft\.?|featuring|при\s+уч\.?|при\s+участии|with|w/)\s+[^\)\]]+)[\)\]]"""), " $1 ")

        // Replace protected band names with placeholders preserving original matched text
        val restoredMap = HashMap<String, String>()
        for ((regex, token) in PROTECTED_REGEXES) {
            work = regex.replace(work) { match ->
                restoredMap[token] = match.value
                token
            }
        }

        val rawParts = work.split(SPLIT_REGEX)
        return rawParts.mapNotNull { part ->
            val trimmed = part.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            TOKEN_RESTORE_REGEX.replace(trimmed) { m ->
                restoredMap[m.value] ?: m.value
            }
        }
    }

    private fun extractFeaturedFromTitle(rawTitle: String): List<String> {
        val found = ArrayList<String>(2)
        val bracketMatches = TITLE_FEAT_BRACKET_REGEX.findAll(rawTitle).toList()
        if (bracketMatches.isNotEmpty()) {
            for (m in bracketMatches) {
                val inner = m.groupValues[1]
                    .replace(NON_ARTIST_TAIL_REGEX, "")
                    .trim()
                if (inner.isNotBlank()) found += inner
            }
        } else {
            TITLE_FEAT_TAIL_REGEX.find(rawTitle)?.let { m ->
                val inner = m.groupValues[1]
                    .replace(NON_ARTIST_TAIL_REGEX, "")
                    .trim()
                if (inner.isNotBlank()) found += inner
            }
        }
        return found
    }

    private fun cleanArtistToken(raw: String): String {
        return raw
            .replace(Regex("^[\\s,;:|&＆/\\\\+•()\\[\\]{}\"']+"), "")
            .replace(Regex("[\\s,;:|&＆/\\\\+•()\\[\\]{}\"']+$"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }
}
