package xyz.x91m0n.oxsong.data.scanner

data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val isSynced: Boolean = true,
    val words: List<LyricWord> = emptyList()
)

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TAG_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>\s*([^<]+)""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        var offsetMs = 0L
        OFFSET_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
            offsetMs = it
        }

        val syncedLines = mutableListOf<LyricLine>()
        val rawLines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        for (line in rawLines) {
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) continue
            val body = line.replace(TIMESTAMP_REGEX, "").trim()
            if (body.isEmpty()) continue

            // Check for Enhanced LRC (ELRC) word-level tags: <mm:ss.xx>word
            val wordMatches = WORD_TAG_REGEX.findAll(body).toList()
            val cleanText = if (wordMatches.isNotEmpty()) {
                wordMatches.joinToString(" ") { it.groupValues[4].trim() }.replace(Regex("\\s+"), " ").trim()
            } else {
                body
            }
            if (cleanText.isEmpty()) continue

            for (match in matches) {
                val lineTimeMs = toMs(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues.getOrNull(3).orEmpty(),
                    offsetMs
                ) ?: continue

                val elrcWords = if (wordMatches.isNotEmpty()) {
                    wordMatches.mapIndexedNotNull { idx, wm ->
                        val start = toMs(
                            wm.groupValues[1],
                            wm.groupValues[2],
                            wm.groupValues.getOrNull(3).orEmpty(),
                            offsetMs
                        ) ?: return@mapIndexedNotNull null
                        val nextStart = wordMatches.getOrNull(idx + 1)?.let { nwm ->
                            toMs(nwm.groupValues[1], nwm.groupValues[2], nwm.groupValues.getOrNull(3).orEmpty(), offsetMs)
                        } ?: (start + 700L)
                        LyricWord(
                            text = wm.groupValues[4].trim(),
                            startMs = start,
                            endMs = maxOf(start + 120L, nextStart)
                        )
                    }.filter { it.text.isNotEmpty() }
                } else {
                    emptyList()
                }

                syncedLines += LyricLine(
                    timeMs = lineTimeMs,
                    text = cleanText,
                    isSynced = true,
                    words = elrcWords
                )
            }
        }

        if (syncedLines.isNotEmpty()) {
            val sorted = syncedLines.sortedBy { it.timeMs }
            return synthesizeWordTimings(sorted)
        }

        return rawLines
            .filterNot { it.startsWith("[") && it.endsWith("]") && it.contains(":") }
            .mapIndexed { idx, line -> LyricLine(timeMs = idx.toLong(), text = line, isSynced = false) }
    }

    /**
     * Synthesizes natural syllable/punctuation-weighted word timings for line-synced LRC files
     * so karaoke mode sweeps smoothly word-by-word even when the source lacks ELRC tags.
     */
    internal fun synthesizeWordTimings(lines: List<LyricLine>): List<LyricLine> {
        return lines.mapIndexed { idx, line ->
            if (!line.isSynced || line.words.isNotEmpty()) return@mapIndexed line
            val tokens = line.text.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) return@mapIndexed line

            val nextStart = lines.getOrNull(idx + 1)?.timeMs
            val maxNaturalWindow = (tokens.size * 680L + 900L).coerceIn(1_200L, 9_500L)
            val gap = if (nextStart != null && nextStart > line.timeMs) {
                (nextStart - line.timeMs - 140L).coerceIn(600L, maxNaturalWindow)
            } else {
                maxNaturalWindow
            }

            val weights = tokens.map { wordWeight(it) }
            val totalWeight = weights.sum().coerceAtLeast(1.0)
            var cursor = line.timeMs
            val words = tokens.mapIndexed { wIdx, token ->
                val slice = ((weights[wIdx] / totalWeight) * gap).toLong().coerceAtLeast(90L)
                val end = if (wIdx == tokens.lastIndex) {
                    maxOf(cursor + 90L, line.timeMs + gap)
                } else {
                    cursor + slice
                }
                val word = LyricWord(text = token, startMs = cursor, endMs = end)
                cursor = end
                word
            }
            line.copy(words = words)
        }
    }

    private fun wordWeight(token: String): Double {
        val vowels = token.count { it.lowercaseChar() in "аеёиоуыэюяaeiouy" }.coerceAtLeast(1)
        val lastCh = token.lastOrNull()
        val punctPause = if (lastCh != null && lastCh in ",.;:!?—") 0.65 else 0.0
        return vowels * 0.75 + token.length * 0.18 + punctPause
    }

    private fun toMs(minStr: String, secStr: String, fracRaw: String, offsetMs: Long): Long? {
        val min = minStr.toLongOrNull() ?: return null
        val sec = secStr.toLongOrNull() ?: return null
        val fracMs = when (fracRaw.length) {
            0 -> 0L
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return (min * 60_000L + sec * 1_000L + fracMs - offsetMs).coerceAtLeast(0L)
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || !lines.first().isSynced) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    fun findActiveWordIndex(line: LyricLine, positionMs: Long): Int {
        if (line.words.isEmpty()) return -1
        if (positionMs < line.words.first().startMs) return -1
        var lo = 0
        var hi = line.words.lastIndex
        var ans = line.words.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (line.words[mid].startMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }
}
