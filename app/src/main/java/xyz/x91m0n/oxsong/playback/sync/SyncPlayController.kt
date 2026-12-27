package xyz.x91m0n.oxsong.playback.sync

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.p2p.LocalTransferService
import xyz.x91m0n.oxsong.data.p2p.P2pTransferManager
import xyz.x91m0n.oxsong.data.p2p.SharedTrackDto
import xyz.x91m0n.oxsong.data.p2p.SyncWireMessage
import xyz.x91m0n.oxsong.data.p2p.TrackFingerprintMatcher
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.playback.PlaybackController
import xyz.x91m0n.oxsong.playback.PlaybackSource
import xyz.x91m0n.oxsong.playback.PlaybackSourceKind
import java.util.concurrent.atomic.AtomicLong

enum class SyncPlayRole {
    IDLE,
    HOST,
    GUEST
}

data class SyncPlayUiState(
    val role: SyncPlayRole = SyncPlayRole.IDLE,
    val connectedPeersCount: Int = 0,
    val hostIp: String? = null,
    val hostPort: Int = 0,
    val rttMs: Long = 0L,
    val clockOffsetMs: Long = 0L,
    val lastDriftMs: Long = 0L,
    val appliedSpeedMultiplier: Float = 1.0f,
    val audioOffsetMs: Long = 0L,
    val isStreamingFromHost: Boolean = false,
    val activeRemoteTrack: SharedTrackDto? = null,
    val autoSaveStreamedTracks: Boolean = false,
    val savingTrackInProgress: Boolean = false,
    val savedTrackTokens: Set<String> = emptySet(),
    val statusMessage: String = "Не подключено",
    val errorMessage: String? = null
)

/**
 * Offline Local SyncPlay session coordinator.
 * Host serves tracks over HTTP (Range 206) + broadcasts playback state over WebSocket.
 * Guest synchronizes clocks via RTT PING/PONG, plays local match if present or streams
 * from host, and applies smooth drift correction (0.985x–1.015x) or hard seeks.
 */
class SyncPlayController(
    private val context: Context,
    private val repository: MusicRepository,
    private val playbackController: PlaybackController,
    private val p2pManager: P2pTransferManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val revisionCounter = AtomicLong(0L)

    private val _state = MutableStateFlow(SyncPlayUiState())
    val state: StateFlow<SyncPlayUiState> = _state.asStateFlow()

    private var heartbeatJob: Job? = null
    private var pingJob: Job? = null
    private var guestSocket: WebSocket? = null
    private val clockSamples = ArrayDeque<ClockSample>()
    private var lastLoadedTrackToken: String? = null
    private var lastHostSnapshot: SyncWireMessage? = null

    init {
        p2pManager.syncActiveProvider = {
            val st = _state.value
            (st.role == SyncPlayRole.HOST) to playbackController.state.value.currentTrack?.title
        }
        p2pManager.onSyncClientConnected = { clientId ->
            if (_state.value.role == SyncPlayRole.HOST) {
                val count = p2pManager.server.connectedSyncClients
                _state.update {
                    it.copy(
                        connectedPeersCount = count,
                        statusMessage = "Подключено устройств: $count"
                    )
                }
                scope.launch { sendCurrentHostState(targetClientId = clientId) }
            }
        }
        p2pManager.onSyncClientDisconnected = {
            if (_state.value.role == SyncPlayRole.HOST) {
                val count = p2pManager.server.connectedSyncClients
                _state.update {
                    it.copy(
                        connectedPeersCount = count,
                        statusMessage = if (count > 0) "Подключено устройств: $count" else "Ожидание подключения…"
                    )
                }
            }
        }
        p2pManager.onSyncWireMessage = { clientId, msg ->
            handleHostIncomingMessage(clientId, msg)
        }
    }

    fun startHost() {
        stopSession()
        val (ip, port) = p2pManager.ensureServerRunning()
        playbackController.onLocalPlaybackAction = {
            if (_state.value.role == SyncPlayRole.HOST) {
                sendCurrentHostState(targetClientId = null)
            }
        }
        _state.update {
            it.copy(
                role = SyncPlayRole.HOST,
                hostIp = ip,
                hostPort = port,
                connectedPeersCount = p2pManager.server.connectedSyncClients,
                isStreamingFromHost = false,
                activeRemoteTrack = null,
                statusMessage = "Хост активен · $ip:$port",
                errorMessage = null
            )
        }
        LocalTransferService.start(context, "SyncPlay хост", "Ожидание гостей · $ip:$port")

        heartbeatJob = scope.launch {
            while (isActive && _state.value.role == SyncPlayRole.HOST) {
                if (p2pManager.server.connectedSyncClients > 0) {
                    sendCurrentHostState(targetClientId = null)
                }
                delay(2_000L)
            }
        }
    }

    fun joinHost(hostIp: String, port: Int) {
        val cleanIp = hostIp.trim()
        if (cleanIp.isBlank() || port !in 1..65_535) {
            _state.update { it.copy(errorMessage = "Укажите корректный IP и порт") }
            return
        }
        stopSession()
        clockSamples.clear()
        lastLoadedTrackToken = null
        lastHostSnapshot = null

        _state.update {
            it.copy(
                role = SyncPlayRole.GUEST,
                hostIp = cleanIp,
                hostPort = port,
                statusMessage = "Подключение к $cleanIp:$port…",
                errorMessage = null
            )
        }

        val req = Request.Builder()
            .url("ws://$cleanIp:$port/ws/sync")
            .build()

        guestSocket = p2pManager.httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    _state.update { it.copy(statusMessage = "Синхронизация часов…") }
                    LocalTransferService.start(context, "SyncPlay гость", "Подключено к $cleanIp:$port")
                    // 5 rapid initial RTT calibration pings
                    repeat(5) {
                        sendPing(webSocket)
                        delay(120L)
                    }
                    pingJob?.cancel()
                    pingJob = scope.launch {
                        while (isActive && _state.value.role == SyncPlayRole.GUEST) {
                            delay(4_000L)
                            guestSocket?.let { sendPing(it) }
                        }
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val msg = runCatching { json.decodeFromString<SyncWireMessage>(text) }.getOrNull() ?: return
                scope.launch { handleGuestIncomingMessage(msg) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scope.launch {
                    if (_state.value.role == SyncPlayRole.GUEST) {
                        playbackController.setSyncSpeedMultiplier(1.0f)
                        _state.update {
                            it.copy(
                                role = SyncPlayRole.IDLE,
                                statusMessage = "Связь с хостом потеряна",
                                errorMessage = t.message ?: "Ошибка WebSocket"
                            )
                        }
                        if (!p2pManager.state.value.isHosting) {
                            LocalTransferService.stop(context)
                        }
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    if (_state.value.role == SyncPlayRole.GUEST) {
                        playbackController.setSyncSpeedMultiplier(1.0f)
                        _state.update { it.copy(role = SyncPlayRole.IDLE, statusMessage = "Отключено") }
                    }
                }
            }
        })
    }

    fun setAudioOffsetMs(offsetMs: Long) {
        _state.update { it.copy(audioOffsetMs = offsetMs.coerceIn(-300L, 300L)) }
    }

    fun setAutoSaveStreamedTracks(enabled: Boolean) {
        _state.update { it.copy(autoSaveStreamedTracks = enabled) }
    }

    fun saveCurrentRemoteTrack() {
        val st = _state.value
        val dto = st.activeRemoteTrack ?: return
        val ip = st.hostIp ?: return
        val port = st.hostPort
        if (st.savingTrackInProgress || dto.token in st.savedTrackTokens) return

        _state.update { it.copy(savingTrackInProgress = true, statusMessage = "Сохранение «${dto.title}»…") }
        scope.launch {
            val saved = p2pManager.downloadSingleRemoteTrack(ip, port, dto)
            _state.update { cur ->
                if (saved != null) {
                    cur.copy(
                        savingTrackInProgress = false,
                        savedTrackTokens = cur.savedTrackTokens + dto.token,
                        statusMessage = "Сохранено в Music/0xSong: ${dto.title}"
                    )
                } else {
                    cur.copy(
                        savingTrackInProgress = false,
                        errorMessage = "Не удалось сохранить «${dto.title}»"
                    )
                }
            }
        }
    }

    fun stopSession() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        pingJob?.cancel()
        pingJob = null
        playbackController.onLocalPlaybackAction = null
        playbackController.setSyncSpeedMultiplier(1.0f)
        guestSocket?.close(1000, "Session closed")
        guestSocket = null
        lastLoadedTrackToken = null
        lastHostSnapshot = null

        _state.update {
            it.copy(
                role = SyncPlayRole.IDLE,
                connectedPeersCount = 0,
                appliedSpeedMultiplier = 1.0f,
                lastDriftMs = 0L,
                isStreamingFromHost = false,
                activeRemoteTrack = null,
                statusMessage = "Не подключено"
            )
        }
        if (p2pManager.state.value.stagedCount == 0) {
            p2pManager.stopServerIfIdle()
        }
    }

    private fun sendPing(ws: WebSocket) {
        val msg = SyncWireMessage(
            type = "PING",
            clientElapsedMs = SystemClock.elapsedRealtime()
        )
        ws.send(json.encodeToString(msg))
    }

    private fun sendCurrentHostState(targetClientId: String?) {
        val pb = playbackController.state.value
        val track = pb.currentTrack
        val sharedDto = track?.let { p2pManager.registerSyncTrack(it) }
        val msg = SyncWireMessage(
            type = "STATE",
            hostElapsedMs = SystemClock.elapsedRealtime(),
            isPlaying = pb.isPlaying,
            positionMs = playbackController.getExactPositionMs(),
            revision = revisionCounter.incrementAndGet(),
            queueIndex = pb.currentIndex,
            queueSize = pb.queue.size,
            track = sharedDto
        )
        if (targetClientId != null) {
            p2pManager.server.sendToClient(targetClientId, msg)
        } else {
            p2pManager.server.broadcastSync(msg)
        }
    }

    private fun handleHostIncomingMessage(clientId: String, msg: SyncWireMessage) {
        when (msg.type) {
            "PING" -> {
                val pong = SyncWireMessage(
                    type = "PONG",
                    clientElapsedMs = msg.clientElapsedMs,
                    hostElapsedMs = SystemClock.elapsedRealtime()
                )
                p2pManager.server.sendToClient(clientId, pong)
            }
            "CMD" -> {
                scope.launch {
                    when (msg.commandAction) {
                        "PLAY" -> playbackController.setPlayingFromSync(true)
                        "PAUSE" -> playbackController.setPlayingFromSync(false)
                        "SEEK" -> playbackController.seekToFromSync(msg.positionMs)
                    }
                    sendCurrentHostState(targetClientId = null)
                }
            }
        }
    }

    private suspend fun handleGuestIncomingMessage(msg: SyncWireMessage) {
        val nowElapsed = SystemClock.elapsedRealtime()
        when (msg.type) {
            "PONG" -> {
                val sample = ClockSample(
                    clientSentElapsedMs = msg.clientElapsedMs,
                    clientReceivedElapsedMs = nowElapsed,
                    hostElapsedMs = msg.hostElapsedMs
                )
                clockSamples.addLast(sample)
                while (clockSamples.size > 8) clockSamples.removeFirst()
                val offset = SyncDriftCalculator.estimateClockOffsetMs(clockSamples.toList())
                _state.update {
                    it.copy(
                        rttMs = sample.rttMs,
                        clockOffsetMs = offset,
                        statusMessage = "Синхронизировано · RTT ${sample.rttMs} мс"
                    )
                }
            }
            "STATE" -> {
                lastHostSnapshot = msg
                val remoteTrack = msg.track ?: return
                val st = _state.value
                val expectedPos = SyncDriftCalculator.computeExpectedHostPositionMs(
                    hostSnapshotPositionMs = msg.positionMs,
                    hostSnapshotElapsedMs = msg.hostElapsedMs,
                    hostIsPlaying = msg.isPlaying,
                    nowClientElapsedMs = nowElapsed,
                    clockOffsetMs = st.clockOffsetMs,
                    audioOffsetMs = st.audioOffsetMs
                )

                if (lastLoadedTrackToken != remoteTrack.token) {
                    lastLoadedTrackToken = remoteTrack.token
                    val localMatch = withContext(Dispatchers.IO) {
                        val allLocal = repository.db.trackDao().getAll()
                        TrackFingerprintMatcher.findLocalMatch(remoteTrack, allLocal)
                    }
                    if (localMatch != null) {
                        _state.update {
                            it.copy(
                                isStreamingFromHost = false,
                                activeRemoteTrack = remoteTrack,
                                statusMessage = "Локальный файл: ${localMatch.title}"
                            )
                        }
                        playbackController.playTrackFromList(
                            tracks = listOf(localMatch),
                            track = localMatch,
                            reason = "SyncPlay",
                            source = PlaybackSource(PlaybackSourceKind.SYNC_PLAY, st.hostIp ?: "Хост")
                        )
                        playbackController.seekToFromSync(expectedPos)
                        playbackController.setPlayingFromSync(msg.isPlaying)
                    } else {
                        val ip = st.hostIp ?: return
                        val port = st.hostPort
                        val streamUrl = "http://$ip:$port/api/track/${remoteTrack.token}"
                        val artUrl = "http://$ip:$port/api/art/${remoteTrack.token}"
                        val syntheticTrack = TrackEntity(
                            id = -remoteTrack.token.hashCode().toLong().coerceAtLeast(1L),
                            contentUri = streamUrl,
                            title = remoteTrack.title,
                            artist = remoteTrack.artist,
                            album = remoteTrack.album,
                            albumId = 0L,
                            durationMs = remoteTrack.durationMs,
                            sizeBytes = remoteTrack.sizeBytes,
                            dateAddedSec = System.currentTimeMillis() / 1000L,
                            folderPath = "",
                            fileName = remoteTrack.fileName,
                            mimeType = remoteTrack.mimeType,
                            codecLabel = remoteTrack.codecLabel,
                            bitrateBps = if (remoteTrack.durationMs > 0) ((remoteTrack.sizeBytes * 8000L) / remoteTrack.durationMs).toInt() else 0,
                            sampleRateHz = 0,
                            bitDepth = 0,
                            channels = 2,
                            replayGainTrackDb = null,
                            replayGainAlbumDb = null,
                            year = 0,
                            trackNumber = 0,
                            embeddedLyrics = remoteTrack.rawLrc,
                            detailsProbed = true
                        )
                        _state.update {
                            it.copy(
                                isStreamingFromHost = true,
                                activeRemoteTrack = remoteTrack,
                                statusMessage = "Стрим с хоста: ${remoteTrack.title}"
                            )
                        }
                        playbackController.playSingleRemoteTrack(
                            track = syntheticTrack,
                            remoteArtUrl = artUrl,
                            rawLrc = remoteTrack.rawLrc,
                            startPositionMs = expectedPos,
                            playImmediately = msg.isPlaying,
                            sourceTitle = st.hostIp ?: "Хост"
                        )
                        if (st.autoSaveStreamedTracks && remoteTrack.token !in st.savedTrackTokens) {
                            saveCurrentRemoteTrack()
                        }
                    }
                    return
                }

                // Already on the matching track: synchronize play/pause and drift smoothly
                if (playbackController.state.value.isPlaying != msg.isPlaying) {
                    playbackController.setPlayingFromSync(msg.isPlaying)
                }
                val actualPos = playbackController.getExactPositionMs()
                val driftMs = expectedPos - actualPos
                val action = SyncDriftCalculator.computeCorrection(
                    expectedHostPosMs = expectedPos,
                    actualGuestPosMs = actualPos,
                    isPlaying = msg.isPlaying
                )
                val appliedSpeed = when (action) {
                    is DriftAction.NoOp -> {
                        playbackController.setSyncSpeedMultiplier(1.0f)
                        1.0f
                    }
                    is DriftAction.AdjustSpeed -> {
                        playbackController.setSyncSpeedMultiplier(action.multiplier)
                        action.multiplier
                    }
                    is DriftAction.HardSeek -> {
                        playbackController.setSyncSpeedMultiplier(1.0f)
                        playbackController.seekToFromSync(action.targetPositionMs)
                        1.0f
                    }
                }
                _state.update {
                    it.copy(
                        lastDriftMs = driftMs,
                        appliedSpeedMultiplier = appliedSpeed
                    )
                }
            }
        }
    }
}
