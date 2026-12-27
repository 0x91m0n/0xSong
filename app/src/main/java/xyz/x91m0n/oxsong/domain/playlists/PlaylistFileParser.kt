package xyz.x91m0n.oxsong.domain.playlists

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import xyz.x91m0n.oxsong.data.db.TrackEntity
import java.net.URLDecoder

data class PlaylistEntryRef(
    val rawPath: String,
    val extInfLabel: String? = null
)

data class ImportedPlaylistDraft(
    val name: String,
    val entries: List<PlaylistEntryRef>
)

object PlaylistFileParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val PLS_FILE_REGEX = Regex("""^file(\d+)\s*=\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val PLS_TITLE_REGEX = Regex("""^title(\d+)\s*=\s*(.+)$""", RegexOption.IGNORE_CASE)

    fun parseM3u(name: String, rawText: String): ImportedPlaylistDraft {
        val cleaned = rawText.removePrefix("\uFEFF")
        val entries = mutableListOf<PlaylistEntryRef>()
        var pendingExtInf: String? = null

        for (rawLine in cleaned.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val afterComma = line.substringAfter(',', "").trim()
                pendingExtInf = afterComma.takeIf { it.isNotBlank() }
                continue
            }
            if (line.startsWith("#")) continue
            entries += PlaylistEntryRef(
                rawPath = normalizePath(line),
                extInfLabel = pendingExtInf
            )
            pendingExtInf = null
        }

        return ImportedPlaylistDraft(name = name.trim().ifBlank { "Импорт" }, entries = entries)
    }

    fun parsePls(name: String, rawText: String): ImportedPlaylistDraft {
        val cleaned = rawText.removePrefix("\uFEFF")
        val files = sortedMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()

        for (rawLine in cleaned.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("[")) continue
            PLS_FILE_REGEX.matchEntire(line)?.let { m ->
                val idx = m.groupValues[1].toIntOrNull() ?: return@let
                files[idx] = normalizePath(m.groupValues[2].trim())
            }
            PLS_TITLE_REGEX.matchEntire(line)?.let { m ->
                val idx = m.groupValues[1].toIntOrNull() ?: return@let
                titles[idx] = m.groupValues[2].trim()
            }
        }

        val entries = files.entries.map { (idx, path) ->
            PlaylistEntryRef(rawPath = path, extInfLabel = titles[idx]?.takeIf { it.isNotBlank() })
        }
        return ImportedPlaylistDraft(name = name.trim().ifBlank { "Импорт" }, entries = entries)
    }

    fun parseJsonPlaylists(fallbackName: String, rawJson: String): List<ImportedPlaylistDraft> {
        val root = runCatching { json.parseToJsonElement(rawJson.removePrefix("\uFEFF")) }.getOrNull()
            ?: return emptyList()

        val result = mutableListOf<ImportedPlaylistDraft>()
        when (root) {
            is JsonObject -> {
                val playlistsArr = root["playlists"] as? JsonArray
                if (playlistsArr != null) {
                    playlistsArr.forEach { el ->
                        parseSingleJsonPlaylist(fallbackName, el)?.let(result::add)
                    }
                } else {
                    parseSingleJsonPlaylist(fallbackName, root)?.let(result::add)
                }
            }
            is JsonArray -> {
                root.forEach { el ->
                    parseSingleJsonPlaylist(fallbackName, el)?.let(result::add)
                }
            }
            else -> Unit
        }
        return result.filter { it.entries.isNotEmpty() }
    }

    private fun parseSingleJsonPlaylist(fallbackName: String, el: JsonElement): ImportedPlaylistDraft? {
        val obj = el as? JsonObject ?: return null
        val name = obj["name"]?.jsonPrimitive?.contentOrNull
            ?: obj["title"]?.jsonPrimitive?.contentOrNull
            ?: fallbackName
        val items = (obj["songs"] ?: obj["tracks"] ?: obj["items"] ?: obj["entries"]) as? JsonArray
            ?: return null

        val refs = items.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                    PlaylistEntryRef(rawPath = normalizePath(it))
                }
                is JsonObject -> {
                    val path = listOf("path", "data", "_data", "filePath", "uri", "fileName", "file")
                        .firstNotNullOfOrNull { k -> item[k]?.jsonPrimitive?.contentOrNull }
                        .orEmpty()
                    val title = item["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val artist = item["artist"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val label = when {
                        artist.isNotBlank() && title.isNotBlank() -> "$artist - $title"
                        title.isNotBlank() -> title
                        else -> null
                    }
                    if (path.isBlank() && label.isNullOrBlank()) null
                    else PlaylistEntryRef(rawPath = normalizePath(path), extInfLabel = label)
                }
                else -> null
            }
        }
        return if (refs.isEmpty()) null else ImportedPlaylistDraft(name.trim().ifBlank { fallbackName }, refs)
    }

    fun matchTracks(
        entries: List<PlaylistEntryRef>,
        library: List<TrackEntity>
    ): Pair<List<Long>, Int> {
        if (entries.isEmpty()) return emptyList<Long>() to 0

        val byFullPath = HashMap<String, Long>(library.size)
        val byFileName = HashMap<String, Long>(library.size)
        val byStem = HashMap<String, Long>(library.size)
        val byArtistTitle = HashMap<String, Long>(library.size)
        val byTitle = HashMap<String, Long>(library.size)

        for (t in library) {
            val full = normalizePath("${t.folderPath.trimEnd('/')}/${t.fileName}").lowercase()
            byFullPath.putIfAbsent(full, t.id)
            val fname = t.fileName.trim().lowercase()
            if (fname.isNotEmpty()) {
                byFileName.putIfAbsent(fname, t.id)
                val stem = fname.substringBeforeLast('.')
                if (stem.isNotEmpty()) byStem.putIfAbsent(stem, t.id)
            }
            val titleKey = normalizeLabel(t.title)
            val artistKey = normalizeLabel(t.artist)
            if (titleKey.isNotEmpty()) {
                byTitle.putIfAbsent(titleKey, t.id)
                if (artistKey.isNotEmpty()) {
                    byArtistTitle.putIfAbsent("$artistKey|$titleKey", t.id)
                }
            }
        }

        val matched = mutableListOf<Long>()
        var unmatched = 0

        for (entry in entries) {
            val normPath = normalizePath(entry.rawPath)
            val lowerPath = normPath.lowercase()
            val fname = lowerPath.substringAfterLast('/').substringAfterLast('\\')
            val stem = fname.substringBeforeLast('.')

            var id: Long? = null
            if (lowerPath.isNotEmpty()) {
                id = byFullPath[lowerPath]
                    ?: byFullPath.entries.firstOrNull { (k, _) ->
                        k.endsWith("/$lowerPath") || lowerPath.endsWith(k.substringAfter("emulated/0/", k))
                    }?.value
                    ?: byFileName[fname]
                    ?: byStem[stem]
            }

            if (id == null && !entry.extInfLabel.isNullOrBlank()) {
                val lbl = entry.extInfLabel.trim()
                val dashIdx = lbl.indexOf(" - ")
                if (dashIdx > 0) {
                    val left = normalizeLabel(lbl.substring(0, dashIdx))
                    val right = normalizeLabel(lbl.substring(dashIdx + 3))
                    id = byArtistTitle["$left|$right"]
                        ?: byArtistTitle["$right|$left"]
                        ?: byTitle[right]
                        ?: byTitle[left]
                } else {
                    id = byTitle[normalizeLabel(lbl)]
                }
            }

            if (id != null) matched += id else unmatched++
        }
        return matched to unmatched
    }

    internal fun normalizePath(raw: String): String {
        var s = raw.trim().replace('\\', '/')
        if (s.startsWith("file://", ignoreCase = true)) {
            s = s.substring(7)
        }
        if (s.contains('%')) {
            s = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
        }
        return s.trim()
    }

    private fun normalizeLabel(s: String): String =
        s.trim().lowercase().replace(Regex("""\s+"""), " ")
}
