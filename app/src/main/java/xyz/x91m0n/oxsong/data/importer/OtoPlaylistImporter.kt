package xyz.x91m0n.oxsong.data.importer

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.domain.playlists.ImportedPlaylistDraft
import xyz.x91m0n.oxsong.domain.playlists.PlaylistEntryRef
import xyz.x91m0n.oxsong.domain.playlists.PlaylistFileParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

data class PlaylistImportReport(
    val createdCount: Int,
    val updatedCount: Int,
    val matchedTracks: Int,
    val unmatchedTracks: Int,
    val sourcesScanned: Int
)

object OtoPlaylistImporter {

    @Suppress("DEPRECATION")
    suspend fun importFromDeviceAuto(
        context: Context,
        repo: MusicRepository,
        library: List<TrackEntity>
    ): PlaylistImportReport {
        var sources = 0
        var created = 0
        var updated = 0
        var matchedTotal = 0
        var unmatchedTotal = 0

        val libIds = library.map { it.id }.toHashSet()
        val existingByName = loadExistingPlaylistsByName(repo)

        // 1. Scan Android MediaStore.Audio.Playlists (classic Oto Music / Android playlists)
        runCatching {
            val playlistUri = MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI
            val projection = arrayOf(MediaStore.Audio.Playlists._ID, MediaStore.Audio.Playlists.NAME)
            context.contentResolver.query(playlistUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Playlists._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Playlists.NAME)
                while (cursor.moveToNext()) {
                    val plId = cursor.getLong(idCol)
                    val plName = cursor.getString(nameCol).orEmpty().trim()
                    if (plName.isEmpty()) continue
                    sources++

                    val memberIds = mutableListOf<Long>()
                    val fallbackRefs = mutableListOf<PlaylistEntryRef>()
                    val membersUri = MediaStore.Audio.Playlists.Members.getContentUri("external", plId)
                    val memProj = arrayOf(
                        MediaStore.Audio.Playlists.Members.AUDIO_ID,
                        MediaStore.Audio.Media.DATA,
                        MediaStore.Audio.Media.DISPLAY_NAME,
                        MediaStore.Audio.Media.TITLE,
                        MediaStore.Audio.Media.ARTIST
                    )
                    runCatching {
                        context.contentResolver.query(
                            membersUri,
                            memProj,
                            null,
                            null,
                            MediaStore.Audio.Playlists.Members.PLAY_ORDER
                        )?.use { mc ->
                            val audioIdCol = mc.getColumnIndex(MediaStore.Audio.Playlists.Members.AUDIO_ID)
                            val dataCol = mc.getColumnIndex(MediaStore.Audio.Media.DATA)
                            val dispCol = mc.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                            val titleCol = mc.getColumnIndex(MediaStore.Audio.Media.TITLE)
                            val artistCol = mc.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                            while (mc.moveToNext()) {
                                val audioId = if (audioIdCol >= 0) mc.getLong(audioIdCol) else -1L
                                if (audioId in libIds) {
                                    memberIds += audioId
                                } else {
                                    val path = (if (dataCol >= 0) mc.getString(dataCol) else null)
                                        ?: (if (dispCol >= 0) mc.getString(dispCol) else null)
                                        ?: ""
                                    val title = if (titleCol >= 0) mc.getString(titleCol).orEmpty() else ""
                                    val artist = if (artistCol >= 0) mc.getString(artistCol).orEmpty() else ""
                                    val lbl = if (artist.isNotBlank() && title.isNotBlank()) "$artist - $title" else title
                                    fallbackRefs += PlaylistEntryRef(path, lbl.takeIf { it.isNotBlank() })
                                }
                            }
                        }
                    }

                    val (fallbackMatched, fallbackUnmatched) = PlaylistFileParser.matchTracks(fallbackRefs, library)
                    val allMatched = (memberIds + fallbackMatched).distinct()
                    if (allMatched.isNotEmpty()) {
                        val wasCreated = upsertPlaylist(repo, existingByName, plName, allMatched)
                        if (wasCreated) created++ else updated++
                    }
                    matchedTotal += allMatched.size
                    unmatchedTotal += fallbackUnmatched
                }
            }
        }

        // 2. Scan MediaStore.Files for exported .m3u / .m3u8 / .pls playlist files
        runCatching {
            val filesUri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.DATA
            )
            val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.m3u%' OR ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.pls'"
            context.contentResolver.query(filesUri, projection, selection, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                while (cursor.moveToNext()) {
                    val fileName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val lower = fileName.lowercase()
                    if (!lower.endsWith(".m3u") && !lower.endsWith(".m3u8") && !lower.endsWith(".pls")) continue

                    val rawText = runCatching {
                        if (dataPath.isNotBlank() && File(dataPath).canRead()) {
                            File(dataPath).readText(Charsets.UTF_8)
                        } else if (idCol >= 0) {
                            val itemUri = Uri.withAppendedPath(filesUri, cursor.getLong(idCol).toString())
                            context.contentResolver.openInputStream(itemUri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                        } else null
                    }.getOrNull() ?: continue

                    sources++
                    val plName = fileName.substringBeforeLast('.').trim().ifBlank { "Импорт" }
                    val draft = if (lower.endsWith(".pls")) {
                        PlaylistFileParser.parsePls(plName, rawText)
                    } else {
                        PlaylistFileParser.parseM3u(plName, rawText)
                    }
                    val (matched, unmatched) = PlaylistFileParser.matchTracks(draft.entries, library)
                    val uniqueMatched = matched.distinct()
                    if (uniqueMatched.isNotEmpty()) {
                        val wasCreated = upsertPlaylist(repo, existingByName, draft.name, uniqueMatched)
                        if (wasCreated) created++ else updated++
                    }
                    matchedTotal += uniqueMatched.size
                    unmatchedTotal += unmatched
                }
            }
        }

        return PlaylistImportReport(created, updated, matchedTotal, unmatchedTotal, sources)
    }

    suspend fun importFromUris(
        context: Context,
        uris: List<Uri>,
        repo: MusicRepository,
        library: List<TrackEntity>
    ): PlaylistImportReport {
        var sources = 0
        var created = 0
        var updated = 0
        var matchedTotal = 0
        var unmatchedTotal = 0

        val existingByName = loadExistingPlaylistsByName(repo)
        val drafts = mutableListOf<ImportedPlaylistDraft>()

        for (uri in uris) {
            val fileName = queryDisplayName(context, uri)
            val lower = fileName.lowercase()
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull() ?: continue

            sources++
            val baseName = fileName.substringBeforeLast('.').trim().ifBlank { "Импорт" }

            when {
                lower.endsWith(".zip") -> {
                    runCatching {
                        ZipInputStream(bytes.inputStream()).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null) {
                                if (!entry.isDirectory) {
                                    val entryName = entry.name.substringAfterLast('/')
                                    val elower = entryName.lowercase()
                                    val eBase = entryName.substringBeforeLast('.').ifBlank { baseName }
                                    val content = readZipEntryBytes(zis).toString(Charsets.UTF_8)
                                    parseByExtension(elower, eBase, content).forEach(drafts::add)
                                }
                                zis.closeEntry()
                                entry = zis.nextEntry
                            }
                        }
                    }
                }
                else -> {
                    val content = bytes.toString(Charsets.UTF_8)
                    parseByExtension(lower, baseName, content).forEach(drafts::add)
                }
            }
        }

        for (draft in drafts) {
            val (matched, unmatched) = PlaylistFileParser.matchTracks(draft.entries, library)
            val uniqueMatched = matched.distinct()
            if (uniqueMatched.isNotEmpty()) {
                val wasCreated = upsertPlaylist(repo, existingByName, draft.name, uniqueMatched)
                if (wasCreated) created++ else updated++
            }
            matchedTotal += uniqueMatched.size
            unmatchedTotal += unmatched
        }

        return PlaylistImportReport(created, updated, matchedTotal, unmatchedTotal, sources)
    }

    private fun parseByExtension(lowerName: String, baseName: String, content: String): List<ImportedPlaylistDraft> {
        return when {
            lowerName.endsWith(".pls") -> listOf(PlaylistFileParser.parsePls(baseName, content))
            lowerName.endsWith(".json") -> PlaylistFileParser.parseJsonPlaylists(baseName, content)
            lowerName.endsWith(".m3u") || lowerName.endsWith(".m3u8") || lowerName.endsWith(".txt") ->
                listOf(PlaylistFileParser.parseM3u(baseName, content))
            else -> {
                if (content.trimStart().startsWith("{") || content.trimStart().startsWith("[")) {
                    PlaylistFileParser.parseJsonPlaylists(baseName, content)
                } else {
                    listOf(PlaylistFileParser.parseM3u(baseName, content))
                }
            }
        }
    }

    private suspend fun loadExistingPlaylistsByName(repo: MusicRepository): MutableMap<String, Long> {
        val map = mutableMapOf<String, Long>()
        repo.db.playlistDao().getAllPlaylists().forEach { pl ->
            map[pl.name.trim().lowercase()] = pl.id
        }
        return map
    }

    /**
     * Returns true if a new playlist was created, false if an existing one was updated.
     */
    private suspend fun upsertPlaylist(
        repo: MusicRepository,
        existingByName: MutableMap<String, Long>,
        name: String,
        trackIds: List<Long>
    ): Boolean {
        val key = name.trim().lowercase()
        val existingId = existingByName[key]
        val wasCreated = if (existingId != null) {
            val currentIds = repo.db.playlistDao().getTrackIdsForPlaylist(existingId).toHashSet()
            for (tid in trackIds) {
                if (tid !in currentIds) {
                    repo.addTrackToPlaylist(existingId, tid)
                    currentIds += tid
                }
            }
            false
        } else {
            val id = repo.createPlaylist(name.trim(), trackIds)
            existingByName[key] = id
            true
        }
        if (trackIds.isNotEmpty() && MusicRepository.isFavoritesPlaylistName(name)) {
            repo.setTracksFavorite(trackIds, true)
        }
        return wasCreated
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "playlist.m3u"
    }

    private fun readZipEntryBytes(zis: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (true) {
            val read = zis.read(buf)
            if (read <= 0) break
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}
