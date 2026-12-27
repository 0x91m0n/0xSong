package xyz.x91m0n.oxsong.data.p2p

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.data.scanner.MediaStoreThumbnailFetcher
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class P2pUiState(
    val isHosting: Boolean = false,
    val hostIp: String? = null,
    val hostPort: Int = 0,
    val stagedPlaylistName: String? = null,
    val stagedCount: Int = 0,
    val transferInProgress: Boolean = false,
    val transferLabel: String = "",
    val transferDone: Int = 0,
    val transferTotal: Int = 0,
    val transferCurrentBytes: Long = 0L,
    val transferTotalBytes: Long = 0L,
    val lastSummary: String? = null,
    val errorMessage: String? = null
)

/**
 * Application-scoped coordinator for offline P2P Wi-Fi / Wi-Fi Direct track & playlist
 * sharing, embedded HTTP/WebSocket hosting, deduplication, and incremental MediaStore import.
 */
class P2pTransferManager(
    private val context: Context,
    private val repository: MusicRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    val discovery = LocalPeerDiscovery(context)
    val wifiDirect = WifiDirectController(context)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(P2pUiState())
    val state: StateFlow<P2pUiState> = _state.asStateFlow()

    private val stagedTokens = ConcurrentHashMap<String, TrackEntity>()
    private val syncTokens = ConcurrentHashMap<String, TrackEntity>()
    @Volatile
    private var currentManifest = ShareManifestDto(
        sessionId = UUID.randomUUID().toString(),
        senderName = LocalPeerDiscovery.getLocalDeviceName()
    )

    // External SyncPlay hooks attached by SyncPlayController
    @Volatile
    var syncActiveProvider: () -> Pair<Boolean, String?> = { false to null }
    @Volatile
    var onSyncWireMessage: (clientId: String, msg: SyncWireMessage) -> Unit = { _, _ -> }
    @Volatile
    var onSyncClientConnected: (clientId: String) -> Unit = {}
    @Volatile
    var onSyncClientDisconnected: (clientId: String) -> Unit = {}

    val server = LocalMediaHttpServer(
        infoProvider = {
            val (syncOn, syncTitle) = syncActiveProvider()
            PeerInfoDto(
                deviceName = LocalPeerDiscovery.getLocalDeviceName(),
                appVersion = "4.0",
                hostIp = LocalPeerDiscovery.getLocalWifiIpAddress().orEmpty(),
                port = serverPort(),
                shareCount = currentManifest.tracks.size,
                sharePlaylistName = currentManifest.playlistName,
                syncActive = syncOn,
                syncTrackTitle = syncTitle
            )
        },
        manifestProvider = { currentManifest },
        trackStreamProvider = { token -> openTrackStream(token) },
        artBytesProvider = { token -> loadTrackArtBytes(token) },
        onSyncMessage = { clientId, msg -> onSyncWireMessage(clientId, msg) },
        onSyncClientConnected = { clientId -> onSyncClientConnected(clientId) },
        onSyncClientDisconnected = { clientId -> onSyncClientDisconnected(clientId) }
    )

    private fun serverPort(): Int = server.boundPort

    fun ensureServerRunning(): Pair<String, Int> {
        val port = if (server.isRunning) server.boundPort else server.start(DEFAULT_PORT)
        val ip = LocalPeerDiscovery.getLocalWifiIpAddress() ?: "127.0.0.1"
        discovery.advertise(LocalPeerDiscovery.getLocalDeviceName(), port)
        _state.update { it.copy(isHosting = true, hostIp = ip, hostPort = port, errorMessage = null) }
        LocalTransferService.start(
            context,
            title = "0xSong Wi-Fi активен",
            text = "Адрес: $ip:$port"
        )
        return ip to port
    }

    fun registerSyncTrack(track: TrackEntity): SharedTrackDto {
        val token = "sync_${track.id}"
        syncTokens[token] = track
        return SharedTrackDto(
            token = token,
            fileName = track.fileName,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            sizeBytes = track.sizeBytes,
            mimeType = track.mimeType.ifBlank { "audio/flac" },
            codecLabel = track.codecLabel,
            fingerprint = TrackFingerprintMatcher.fingerprintFor(track.title, track.artist, track.durationMs, track.sizeBytes),
            rawLrc = track.embeddedLyrics?.takeIf { it.isNotBlank() }
        )
    }

    fun stageTracksForSharing(tracks: List<TrackEntity>, playlistName: String? = null) {
        if (tracks.isEmpty()) return
        scope.launch {
            stagedTokens.clear()
            val dtoList = ArrayList<SharedTrackDto>(tracks.size)
            for (track in tracks) {
                val token = "t_${track.id}"
                stagedTokens[token] = track
                val lrc = runCatching { repository.resolveLyricsRaw(track) }.getOrNull()
                dtoList += SharedTrackDto(
                    token = token,
                    fileName = track.fileName,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationMs = track.durationMs,
                    sizeBytes = track.sizeBytes,
                    mimeType = track.mimeType.ifBlank { "audio/flac" },
                    codecLabel = track.codecLabel,
                    fingerprint = TrackFingerprintMatcher.fingerprintFor(track.title, track.artist, track.durationMs, track.sizeBytes),
                    rawLrc = lrc
                )
            }
            currentManifest = ShareManifestDto(
                sessionId = UUID.randomUUID().toString(),
                senderName = LocalPeerDiscovery.getLocalDeviceName(),
                playlistName = playlistName,
                tracks = dtoList
            )
            val (ip, port) = ensureServerRunning()
            _state.update {
                it.copy(
                    isHosting = true,
                    hostIp = ip,
                    hostPort = port,
                    stagedPlaylistName = playlistName,
                    stagedCount = dtoList.size,
                    lastSummary = "Готово к отправке: ${dtoList.size} тр."
                )
            }
        }
    }

    fun stopSharing() {
        stagedTokens.clear()
        currentManifest = ShareManifestDto(
            sessionId = UUID.randomUUID().toString(),
            senderName = LocalPeerDiscovery.getLocalDeviceName()
        )
        _state.update { it.copy(stagedPlaylistName = null, stagedCount = 0) }
        val (syncOn, _) = syncActiveProvider()
        if (!syncOn) {
            stopServerIfIdle()
        }
    }

    fun stopServerIfIdle() {
        discovery.stopAdvertising()
        server.stop()
        LocalTransferService.stop(context)
        _state.update { it.copy(isHosting = false, hostPort = 0) }
    }

    suspend fun fetchRemoteManifest(hostIp: String, port: Int): ShareManifestDto? = withContext(Dispatchers.IO) {
        val cleanIp = hostIp.trim()
        if (cleanIp.isBlank() || port !in 1..65_535) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("http://$cleanIp:$port/api/share/manifest")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                json.decodeFromString<ShareManifestDto>(body)
            }
        }.getOrNull()
    }

    fun receiveFromPeer(
        hostIp: String,
        port: Int,
        onComplete: (summary: String) -> Unit = {}
    ) {
        if (_state.value.transferInProgress) return
        scope.launch {
            _state.update {
                it.copy(
                    transferInProgress = true,
                    transferLabel = "Подключение к $hostIp:$port…",
                    transferDone = 0,
                    transferTotal = 0,
                    transferCurrentBytes = 0L,
                    transferTotalBytes = 0L,
                    errorMessage = null
                )
            }
            val manifest = fetchRemoteManifest(hostIp, port)
            if (manifest == null) {
                val msg = "Не удалось получить список треков с $hostIp:$port"
                _state.update { it.copy(transferInProgress = false, errorMessage = msg) }
                withContext(Dispatchers.Main) { onComplete(msg) }
                return@launch
            }
            if (manifest.tracks.isEmpty()) {
                val msg = "На отправителе пока не выбраны треки для передачи"
                _state.update { it.copy(transferInProgress = false, errorMessage = msg) }
                withContext(Dispatchers.Main) { onComplete(msg) }
                return@launch
            }

            LocalTransferService.start(
                context,
                title = "Приём треков по Wi-Fi",
                text = "0 / ${manifest.tracks.size} · ${manifest.senderName}"
            )

            val localTracks = repository.db.trackDao().getAll()
            val resolvedIds = ArrayList<Long>(manifest.tracks.size)
            var downloaded = 0
            var skippedExisting = 0
            var lyricsImported = 0

            manifest.tracks.forEachIndexed { idx, dto ->
                val existing = TrackFingerprintMatcher.findLocalMatch(dto, localTracks)
                if (existing != null) {
                    skippedExisting++
                    resolvedIds += existing.id
                    if (!dto.rawLrc.isNullOrBlank() && existing.embeddedLyrics.isNullOrBlank()) {
                        repository.saveCustomLyrics(existing.id, dto.rawLrc)
                        lyricsImported++
                    }
                    _state.update {
                        it.copy(
                            transferLabel = "Уже есть: ${dto.title}",
                            transferDone = idx + 1,
                            transferTotal = manifest.tracks.size
                        )
                    }
                    return@forEachIndexed
                }

                _state.update {
                    it.copy(
                        transferLabel = "${dto.artist} — ${dto.title}",
                        transferDone = idx,
                        transferTotal = manifest.tracks.size,
                        transferCurrentBytes = 0L,
                        transferTotalBytes = dto.sizeBytes
                    )
                }

                val saved = downloadSingleRemoteTrack(hostIp, port, dto) { bytesWritten ->
                    _state.update { it.copy(transferCurrentBytes = bytesWritten) }
                }
                if (saved != null) {
                    downloaded++
                    resolvedIds += saved.id
                    if (!dto.rawLrc.isNullOrBlank()) lyricsImported++
                }
                _state.update {
                    it.copy(
                        transferDone = idx + 1,
                        transferTotal = manifest.tracks.size
                    )
                }
            }

            val plName = manifest.playlistName?.takeIf { it.isNotBlank() }
            if (plName != null && resolvedIds.isNotEmpty()) {
                val existingPl = repository.db.playlistDao().getAllPlaylists()
                    .firstOrNull { it.name.equals(plName, ignoreCase = true) }
                if (existingPl != null) {
                    repository.addTracksToPlaylist(existingPl.id, resolvedIds)
                } else {
                    repository.createPlaylist(plName, resolvedIds)
                }
            }

            val summary = buildString {
                append("Принято: $downloaded тр.")
                if (skippedExisting > 0) append(" · уже были: $skippedExisting")
                if (lyricsImported > 0) append(" · текстов: $lyricsImported")
                if (plName != null) append(" · плейлист «$plName»")
            }

            if (!_state.value.isHosting && !syncActiveProvider().first) {
                LocalTransferService.stop(context)
            }

            _state.update {
                it.copy(
                    transferInProgress = false,
                    transferLabel = "",
                    lastSummary = summary
                )
            }
            withContext(Dispatchers.Main) { onComplete(summary) }
        }
    }

    suspend fun downloadSingleRemoteTrack(
        hostIp: String,
        port: Int,
        dto: SharedTrackDto,
        onProgress: (Long) -> Unit = {}
    ): TrackEntity? = withContext(Dispatchers.IO) {
        val url = "http://${hostIp.trim()}:$port/api/track/${Uri.encode(dto.token)}"
        runCatching {
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body ?: return@use null
                val totalLen = body.contentLength().takeIf { it > 0L } ?: dto.sizeBytes
                val savedUri = LocalMediaStoreWriter.saveAudioStream(
                    context = context,
                    fileName = dto.fileName,
                    mimeType = dto.mimeType,
                    subfolder = "0xSong",
                    totalBytes = totalLen,
                    inputStream = body.byteStream(),
                    onProgress = onProgress
                ) ?: return@use null

                val imported = repository.importSingleMediaUri(
                    uri = savedUri,
                    fallbackTitle = dto.title,
                    fallbackArtist = dto.artist,
                    fallbackAlbum = dto.album,
                    fallbackDurationMs = dto.durationMs,
                    fallbackFileName = dto.fileName,
                    fallbackMimeType = dto.mimeType,
                    rawLrc = dto.rawLrc
                )
                if (imported != null) {
                    runCatching {
                        MediaStoreThumbnailFetcher.compileToDisk(context, imported.contentUri, imported.albumArtUri, 160)
                        MediaStoreThumbnailFetcher.compileToDisk(context, imported.contentUri, imported.albumArtUri, 720)
                    }
                }
                imported
            }
        }.getOrNull()
    }

    private fun openTrackStream(token: String): StreamSource? {
        val track = stagedTokens[token] ?: syncTokens[token] ?: return null
        val mime = track.mimeType.ifBlank { "audio/flac" }
        val file = File(track.folderPath, track.fileName)
        if (file.exists() && file.canRead() && file.length() > 0L) {
            return StreamSource(
                lengthBytes = file.length(),
                mimeType = mime,
                openRange = { start, length ->
                    runCatching {
                        val fis = FileInputStream(file)
                        if (start > 0L) skipFully(fis, start)
                        BoundedInputStream(fis, length)
                    }.getOrNull()
                }
            )
        }
        val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull() ?: return null
        val resolvedSize = track.sizeBytes.takeIf { it > 0L } ?: runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L)
        if (resolvedSize <= 0L) return null
        return StreamSource(
            lengthBytes = resolvedSize,
            mimeType = mime,
            openRange = { start, length ->
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri) ?: return@runCatching null
                    if (start > 0L) skipFully(stream, start)
                    BoundedInputStream(stream, length)
                }.getOrNull()
            }
        )
    }

    private fun loadTrackArtBytes(token: String): ByteArray? {
        val track = stagedTokens[token] ?: syncTokens[token] ?: return null
        val cached720 = MediaStoreThumbnailFetcher.compiledFileFor(context, track.contentUri, 720)
        if (cached720.exists() && cached720.length() > 0L) {
            return runCatching { cached720.readBytes() }.getOrNull()
        }
        val cached160 = MediaStoreThumbnailFetcher.compiledFileFor(context, track.contentUri, 160)
        if (cached160.exists() && cached160.length() > 0L) {
            return runCatching { cached160.readBytes() }.getOrNull()
        }
        return runCatching {
            MediaStoreThumbnailFetcher.compileToDisk(context, track.contentUri, track.albumArtUri, 720)
            if (cached720.exists()) cached720.readBytes() else null
        }.getOrNull()
    }

    private fun skipFully(stream: InputStream, bytes: Long) {
        var remaining = bytes
        val buf = ByteArray(8 * 1024)
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = stream.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                if (read <= 0) break
                remaining -= read
            }
        }
    }

    private class BoundedInputStream(
        input: InputStream,
        private var remaining: Long
    ) : FilterInputStream(input) {
        override fun read(): Int {
            if (remaining <= 0L) return -1
            val b = super.read()
            if (b >= 0) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0L) return -1
            val max = minOf(len.toLong(), remaining).toInt()
            val n = super.read(b, off, max)
            if (n > 0) remaining -= n
            return n
        }
    }

    companion object {
        const val DEFAULT_PORT = 45880
    }
}
