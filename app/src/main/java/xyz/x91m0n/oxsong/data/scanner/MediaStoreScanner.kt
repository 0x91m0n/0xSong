package xyz.x91m0n.oxsong.data.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.x91m0n.oxsong.data.db.TrackDao
import xyz.x91m0n.oxsong.data.db.TrackEntity
import java.io.File

class MediaStoreScanner(
    private val context: Context,
    private val trackDao: TrackDao
) {
    /**
     * Pass 1: Fast delta scan from MediaStore preserving all user state (favorites, play counts,
     * shuffle exclusions, probed hi-res metadata).
     */
    suspend fun scanLibrary(minDurationSec: Int = 5): Int = withContext(Dispatchers.IO) {
        val existingById = trackDao.getAll().associateBy { it.id }
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.TRACK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.BITRATE)
            }
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
        }.toTypedArray()

        val minDurationMs = (minDurationSec.coerceAtLeast(0)) * 1000L
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.toString())

        val scanned = ArrayList<TrackEntity>(512)
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val yearIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val trackIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val relPathIdx = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            val bitrateIdx = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            @Suppress("DEPRECATION")
            val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val fileName = cursor.getString(nameIdx).orEmpty().ifBlank { "track_$id" }
                val rawTitle = cursor.getString(titleIdx).orEmpty()
                val title = rawTitle.ifBlank { fileName.substringBeforeLast('.') }
                val rawArtist = cursor.getString(artistIdx).orEmpty()
                val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Неизвестный артист" else rawArtist
                val rawAlbum = cursor.getString(albumIdx).orEmpty()
                val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "Неизвестный альбом" else rawAlbum
                val albumId = cursor.getLong(albumIdIdx)
                val durationMs = cursor.getLong(durIdx).coerceAtLeast(0L)
                val sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                val dateAddedSec = cursor.getLong(dateIdx)
                val mimeType = cursor.getString(mimeIdx).orEmpty()
                val year = cursor.getInt(yearIdx)
                val trackNumber = cursor.getInt(trackIdx) % 1000
                val bitrateFromStore = if (bitrateIdx >= 0) cursor.getInt(bitrateIdx) else 0

                val folderPath = when {
                    dataIdx >= 0 && !cursor.getString(dataIdx).isNullOrBlank() -> {
                        File(cursor.getString(dataIdx)).parent.orEmpty().ifBlank { "/" }
                    }
                    relPathIdx >= 0 && !cursor.getString(relPathIdx).isNullOrBlank() -> {
                        cursor.getString(relPathIdx).trimEnd('/')
                    }
                    else -> "Music"
                }

                val codecLabel = inferCodecLabel(mimeType, fileName)
                val estimatedBitrate = when {
                    bitrateFromStore > 1000 -> bitrateFromStore
                    durationMs > 1000 && sizeBytes > 0 -> ((sizeBytes * 8L * 1000L) / durationMs).toInt()
                    else -> 0
                }

                val prev = existingById[id]
                scanned += TrackEntity(
                    id = id,
                    contentUri = uri.toString(),
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = albumId,
                    durationMs = durationMs,
                    sizeBytes = sizeBytes,
                    dateAddedSec = dateAddedSec,
                    folderPath = folderPath,
                    fileName = fileName,
                    mimeType = mimeType,
                    codecLabel = prev?.takeIf { it.detailsProbed }?.codecLabel ?: codecLabel,
                    bitrateBps = prev?.takeIf { it.detailsProbed && it.bitrateBps > 0 }?.bitrateBps ?: estimatedBitrate,
                    sampleRateHz = prev?.sampleRateHz ?: 0,
                    bitDepth = prev?.bitDepth ?: 0,
                    channels = prev?.channels ?: 2,
                    replayGainTrackDb = prev?.replayGainTrackDb,
                    replayGainAlbumDb = prev?.replayGainAlbumDb,
                    year = year,
                    trackNumber = trackNumber,
                    isFavorite = prev?.isFavorite ?: false,
                    isExcludedFromShuffle = prev?.isExcludedFromShuffle ?: false,
                    playCount = prev?.playCount ?: 0,
                    skipCount = prev?.skipCount ?: 0,
                    lastPlayedAtMs = prev?.lastPlayedAtMs ?: 0L,
                    embeddedLyrics = prev?.embeddedLyrics,
                    detailsProbed = prev?.detailsProbed ?: false
                )
            }
        }

        if (scanned.isNotEmpty()) {
            trackDao.upsertAll(scanned)
            val keepSet = scanned.map { it.id }.toHashSet()
            val removedIds = existingById.keys.filter { it !in keepSet }
            removedIds.chunked(500).forEach { chunk ->
                trackDao.deleteByIds(chunk)
            }
        } else {
            trackDao.deleteAll()
        }
        scanned.size
    }

    /**
     * Pass 2: Probe exact stream specs (FLAC bit depth, sample rate, ReplayGain, Vorbis comments,
     * embedded lyrics) for unprobed tracks and commit them in ONE batch transaction to avoid
     * spamming Room Flow invalidations.
     */
    suspend fun probePendingBatch(limit: Int = 80): Int = withContext(Dispatchers.IO) {
        val pending = trackDao.getUnprobed(limit)
        if (pending.isEmpty()) return@withContext 0
        val updated = ArrayList<TrackEntity>(pending.size)
        for (track in pending) {
            updated += computeProbedEntity(track)
        }
        trackDao.upsertAll(updated)
        updated.size
    }

    suspend fun probeTrackDetails(track: TrackEntity): FlacStreamInfo? = withContext(Dispatchers.IO) {
        val (entity, flacInfo) = probeInternal(track)
        trackDao.upsert(entity)
        flacInfo
    }

    /**
     * Incrementally inserts/updates a single newly received MediaStore audio URI
     * without rescanning the entire library.
     */
    suspend fun importSingleUri(
        uri: Uri,
        fallbackTitle: String? = null,
        fallbackArtist: String? = null,
        fallbackAlbum: String? = null,
        fallbackDurationMs: Long = 0L,
        fallbackFileName: String? = null,
        fallbackMimeType: String? = null
    ): TrackEntity? = withContext(Dispatchers.IO) {
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.TRACK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.BITRATE)
            }
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
        }.toTypedArray()

        val rowEntity = runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val idIdx = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val nameIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val yearIdx = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val relPathIdx = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                val bitrateIdx = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                @Suppress("DEPRECATION")
                val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                val id = if (idIdx >= 0) cursor.getLong(idIdx) else (uri.lastPathSegment?.toLongOrNull() ?: return@use null)
                val prev = trackDao.getById(id)
                val fileName = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: fallbackFileName?.takeIf { it.isNotBlank() }
                    ?: "track_$id.flac"
                val rawTitle = (if (titleIdx >= 0) cursor.getString(titleIdx) else null).orEmpty()
                val title = rawTitle.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: fallbackTitle?.takeIf { it.isNotBlank() }
                    ?: fileName.substringBeforeLast('.')
                val rawArtist = (if (artistIdx >= 0) cursor.getString(artistIdx) else null).orEmpty()
                val artist = rawArtist.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: fallbackArtist?.takeIf { it.isNotBlank() }
                    ?: "Неизвестный артист"
                val rawAlbum = (if (albumIdx >= 0) cursor.getString(albumIdx) else null).orEmpty()
                val album = rawAlbum.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: fallbackAlbum?.takeIf { it.isNotBlank() }
                    ?: "0xSong Wi-Fi"
                val albumId = if (albumIdIdx >= 0) cursor.getLong(albumIdIdx) else 0L
                val durationStore = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                val durationMs = durationStore.takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(0L)
                val sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                val dateAddedSec = if (dateIdx >= 0) cursor.getLong(dateIdx).takeIf { it > 0L }
                    ?: (System.currentTimeMillis() / 1000L) else (System.currentTimeMillis() / 1000L)
                val mimeType = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: fallbackMimeType.orEmpty()
                val year = if (yearIdx >= 0) cursor.getInt(yearIdx) else 0
                val trackNumber = if (trackIdx >= 0) cursor.getInt(trackIdx) % 1000 else 0
                val bitrateFromStore = if (bitrateIdx >= 0) cursor.getInt(bitrateIdx) else 0

                val folderPath = when {
                    dataIdx >= 0 && !cursor.getString(dataIdx).isNullOrBlank() ->
                        File(cursor.getString(dataIdx)).parent.orEmpty().ifBlank { "/storage/emulated/0/Music/0xSong" }
                    relPathIdx >= 0 && !cursor.getString(relPathIdx).isNullOrBlank() ->
                        cursor.getString(relPathIdx).trimEnd('/')
                    else -> "Music/0xSong"
                }

                val codecLabel = inferCodecLabel(mimeType, fileName)
                val estimatedBitrate = when {
                    bitrateFromStore > 1000 -> bitrateFromStore
                    durationMs > 1000 && sizeBytes > 0 -> ((sizeBytes * 8L * 1000L) / durationMs).toInt()
                    else -> 0
                }

                TrackEntity(
                    id = id,
                    contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString(),
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = albumId,
                    durationMs = durationMs,
                    sizeBytes = sizeBytes,
                    dateAddedSec = dateAddedSec,
                    folderPath = folderPath,
                    fileName = fileName,
                    mimeType = mimeType,
                    codecLabel = codecLabel,
                    bitrateBps = estimatedBitrate,
                    sampleRateHz = prev?.sampleRateHz ?: 0,
                    bitDepth = prev?.bitDepth ?: 0,
                    channels = prev?.channels ?: 2,
                    replayGainTrackDb = prev?.replayGainTrackDb,
                    replayGainAlbumDb = prev?.replayGainAlbumDb,
                    year = year,
                    trackNumber = trackNumber,
                    isFavorite = prev?.isFavorite ?: false,
                    isExcludedFromShuffle = prev?.isExcludedFromShuffle ?: false,
                    playCount = prev?.playCount ?: 0,
                    skipCount = prev?.skipCount ?: 0,
                    lastPlayedAtMs = prev?.lastPlayedAtMs ?: 0L,
                    embeddedLyrics = prev?.embeddedLyrics,
                    detailsProbed = false
                )
            }
        }.getOrNull() ?: return@withContext null

        val (probed, _) = probeInternal(rowEntity)
        trackDao.upsert(probed)
        probed
    }

    private fun computeProbedEntity(track: TrackEntity): TrackEntity = probeInternal(track).first

    private fun probeInternal(track: TrackEntity): Pair<TrackEntity, FlacStreamInfo?> {
        val uri = Uri.parse(track.contentUri)
        var flacInfo: FlacStreamInfo? = null
        if (track.codecLabel == "FLAC" || track.fileName.endsWith(".flac", ignoreCase = true)) {
            flacInfo = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    FlacMetadataParser.parse(stream)
                }
            }.getOrNull()
        }

        var sampleRate = flacInfo?.sampleRateHz ?: track.sampleRateHz
        var bitDepth = flacInfo?.bitDepth ?: track.bitDepth
        var channels = flacInfo?.channels ?: track.channels
        var bitrate = flacInfo?.estimateBitrateBps(track.sizeBytes)?.takeIf { it > 0 } ?: track.bitrateBps
        var codec = if (flacInfo != null) "FLAC" else track.codecLabel

        if (sampleRate <= 0 || bitrate <= 0) {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        if (sampleRate <= 0 && format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (channels <= 0 && format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (bitrate <= 0 && format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            bitrate = format.getInteger(MediaFormat.KEY_BIT_RATE)
                        }
                        if (bitDepth <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                            format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ) {
                            bitDepth = when (format.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                                android.media.AudioFormat.ENCODING_PCM_8BIT -> 8
                                android.media.AudioFormat.ENCODING_PCM_16BIT -> 16
                                android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
                                else -> bitDepth
                            }
                        }
                        if (codec == "AUDIO") {
                            codec = inferCodecLabel(mime, track.fileName)
                        }
                        break
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { extractor.release() }
            }
        }

        if (bitrate <= 0 && track.durationMs > 1000 && track.sizeBytes > 0) {
            bitrate = ((track.sizeBytes * 8L * 1000L) / track.durationMs).toInt()
        }

        val updated = track.copy(
            codecLabel = codec,
            bitrateBps = bitrate,
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            channels = channels.coerceAtLeast(1),
            replayGainTrackDb = flacInfo?.replayGainTrackDb,
            replayGainAlbumDb = flacInfo?.replayGainAlbumDb,
            embeddedLyrics = flacInfo?.embeddedLyrics ?: track.embeddedLyrics,
            detailsProbed = true
        )
        return updated to flacInfo
    }

    /**
     * Reads FLAC Vorbis comment tags on demand for the Stream Inspector bottom sheet.
     */
    suspend fun readStreamTags(track: TrackEntity): Map<String, String> = withContext(Dispatchers.IO) {
        if (track.codecLabel != "FLAC" && !track.fileName.endsWith(".flac", ignoreCase = true)) {
            return@withContext emptyMap()
        }
        runCatching {
            context.contentResolver.openInputStream(Uri.parse(track.contentUri))?.use { stream ->
                FlacMetadataParser.parse(stream)?.tags
            }
        }.getOrNull().orEmpty()
    }

    /**
     * Attempts to load a sibling `.lrc` file next to the audio file.
     */
    suspend fun findSidecarLrc(track: TrackEntity): String? = withContext(Dispatchers.IO) {
        val baseName = track.fileName.substringBeforeLast('.')
        val candidates = listOf(
            File(track.folderPath, "$baseName.lrc"),
            File(track.folderPath, "${track.title}.lrc"),
            File(track.folderPath, "${track.artist} - ${track.title}.lrc")
        )
        for (file in candidates) {
            if (file.exists() && file.canRead() && file.length() in 1..512_000) {
                return@withContext runCatching { file.readText() }.getOrNull()
            }
        }
        null
    }

    companion object {
        fun inferCodecLabel(mimeType: String, fileName: String): String {
            val mime = mimeType.lowercase()
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when {
                mime.contains("flac") || ext == "flac" -> "FLAC"
                mime.contains("alac") || ext == "alac" -> "ALAC"
                mime.contains("wav") || mime.contains("x-wav") || ext == "wav" -> "WAV"
                mime.contains("opus") || ext == "opus" -> "OPUS"
                mime.contains("ogg") || mime.contains("vorbis") || ext == "ogg" -> "OGG"
                mime.contains("mpeg") || mime.contains("mp3") || ext == "mp3" -> "MP3"
                mime.contains("mp4") || mime.contains("aac") || ext == "m4a" || ext == "aac" -> "M4A"
                mime.contains("aiff") || ext == "aiff" -> "AIFF"
                ext == "ape" -> "APE"
                ext == "dsf" || ext == "dff" -> "DSD"
                else -> ext.uppercase().takeIf { it.isNotBlank() && it.length <= 5 } ?: "AUDIO"
            }
        }
    }
}
