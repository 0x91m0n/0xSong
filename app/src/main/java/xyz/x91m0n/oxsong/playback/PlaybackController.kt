package xyz.x91m0n.oxsong.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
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
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.prefs.ReplayGainMode
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.data.scanner.LrcParser
import xyz.x91m0n.oxsong.data.scanner.LyricLine
import xyz.x91m0n.oxsong.data.scanner.WaveformExtractor
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode
import xyz.x91m0n.oxsong.playback.dsp.AudioDeviceMonitor
import xyz.x91m0n.oxsong.playback.dsp.EqDspParams
import xyz.x91m0n.oxsong.playback.dsp.TenBandEqAudioProcessor

enum class RepeatModeUi { OFF, ALL, ONE }

enum class SleepTimerMode { OFF, MINUTES, END_OF_TRACK }

enum class PlaybackSourceKind {
    WAVE,
    PLAYLIST,
    FAVORITES,
    ALBUM,
    ARTIST,
    FOLDER,
    LIBRARY,
    MIX,
    SYNC_PLAY
}

@Immutable
data class PlaybackSource(
    val kind: PlaybackSourceKind = PlaybackSourceKind.WAVE,
    val title: String = "Волна 0x",
    val moodKey: String? = null
) {
    val isWave: Boolean
        get() = kind == PlaybackSourceKind.WAVE

    val displayBadge: String
        get() = when (kind) {
            PlaybackSourceKind.WAVE -> title
            PlaybackSourceKind.PLAYLIST -> "Плейлист · $title"
            PlaybackSourceKind.FAVORITES -> "Мне нравится"
            PlaybackSourceKind.ALBUM -> "Альбом · $title"
            PlaybackSourceKind.ARTIST -> "Исполнитель · $title"
            PlaybackSourceKind.FOLDER -> "Папка · $title"
            PlaybackSourceKind.LIBRARY -> title
            PlaybackSourceKind.MIX -> "Подборка · $title"
            PlaybackSourceKind.SYNC_PLAY -> "SyncPlay · $title"
        }
}

@Immutable
data class QueueItemUi(
    val track: TrackEntity,
    val reason: String = "Очередь",
    val isRemoteStream: Boolean = false,
    val remoteArtUrl: String? = null,
    val remoteLyrics: String? = null
)

data class PlaybackSyncEvent(
    val action: String, // "PLAY" | "PAUSE" | "SEEK" | "TRACK"
    val track: TrackEntity? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val queueIndex: Int = -1,
    val queueSize: Int = 0
)

@Immutable
data class PlaybackUiState(
    val currentTrack: TrackEntity? = null,
    val currentIndex: Int = -1,
    val queue: List<QueueItemUi> = emptyList(),
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val source: PlaybackSource = PlaybackSource(),
    val shuffleEnabled: Boolean = true,
    val shuffleMode: ShuffleMode = ShuffleMode.TRUE_CSPRNG_DECK,
    val repeatMode: RepeatModeUi = RepeatModeUi.ALL,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val abLoopA: Long? = null,
    val abLoopB: Long? = null,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val lyrics: List<LyricLine> = emptyList(),
    val lyricsLoading: Boolean = false,
    val liveBitrateBps: Int = 0,
    val liveSampleRateHz: Int = 0,
    val liveChannels: Int = 0,
    val eqEnabled: Boolean = false,
    val eqPreampDb: Float = 0f,
    val eqBands: List<Float> = List(10) { 0f },
    val eqPresetName: String = "Flat",
    val activeDeviceKey: String = "speaker",
    val activeDeviceLabel: String = "Динамик",
    val activeDeviceBadge: String = "SPK"
) {
    val activeBitrateKbps: Int
        get() = ((if (liveBitrateBps > 0) liveBitrateBps else currentTrack?.bitrateBps ?: 0) / 1000)

    val activeSampleRateHz: Int
        get() = if (liveSampleRateHz > 0) liveSampleRateHz else currentTrack?.sampleRateHz ?: 0

    val activeBitDepth: Int
        get() = currentTrack?.bitDepth ?: 0

    val formatBadge: String
        get() {
            val t = currentTrack ?: return "—"
            val parts = mutableListOf(t.codecLabel.ifBlank { "AUDIO" })
            if (activeBitrateKbps > 0) parts += "$activeBitrateKbps kb/s"
            if (activeSampleRateHz > 0) {
                val khz = activeSampleRateHz / 1000.0
                parts += if (khz % 1.0 == 0.0) "${khz.toInt()}.0 kHz" else String.format(java.util.Locale.US, "%.1f kHz", khz)
            }
            return parts.joinToString(" · ")
        }
}

class PlaybackController(
    private val context: Context,
    private val repository: MusicRepository,
    val eqProcessor: TenBandEqAudioProcessor,
    val deviceMonitor: AudioDeviceMonitor,
    private val preloadWindow: (List<TrackEntity>) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var trackLoadJob: Job? = null
    private var trackStartedAtMs: Long = 0L
    private var trackStartedTrack: TrackEntity? = null
    private var trackStartedRemote: Boolean = false
    private var accumulatedPlayedMs: Long = 0L
    private var playingSegmentStartElapsedMs: Long = 0L
    private var lastRecordedSegmentKey: String? = null
    private var lastBaseVolume: Float = 1f
    private var syncSpeedMultiplier: Float = 1.0f
    private val pendingServiceActions = mutableListOf<() -> Unit>()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var unshuffledSnapshot: List<QueueItemUi> = emptyList()

    @Volatile
    var onLocalPlaybackAction: ((PlaybackSyncEvent) -> Unit)? = null

    @Volatile
    var chronicSkipIdsProvider: () -> Set<Long> = { emptySet() }

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    /**
     * Separate high-frequency playback position stream so the root UI & snowfall
     * NEVER recompose on every progress tick.
     */
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _waveformBars = MutableStateFlow(FloatArray(WaveformExtractor.BAR_COUNT) { 0.3f })
    val waveformBars: StateFlow<FloatArray> = _waveformBars.asStateFlow()

    init {
        scope.launch {
            deviceMonitor.activeDevice.collect { device ->
                _state.update {
                    it.copy(
                        activeDeviceKey = device.key,
                        activeDeviceLabel = device.label,
                        activeDeviceBadge = device.shortBadge
                    )
                }
                loadEqProfileForDevice(device.key, device.label)
            }
        }
        scope.launch {
            repository.settingsFlow.collect { settings ->
                _state.update { it.copy(shuffleMode = settings.shuffleMode) }
                applyReplayGainForCurrent()
            }
        }
        scope.launch {
            repository.tracksFlow.collect { dbTracks ->
                if (dbTracks.isEmpty()) return@collect
                val byId = dbTracks.associateBy { it.id }
                _state.update { st ->
                    val cur = st.currentTrack
                    val freshCur = cur?.let { byId[it.id] }
                    val updatedCur = if (freshCur != null &&
                        (freshCur.isFavorite != cur.isFavorite || freshCur.isExcludedFromShuffle != cur.isExcludedFromShuffle)
                    ) {
                        cur.copy(
                            isFavorite = freshCur.isFavorite,
                            isExcludedFromShuffle = freshCur.isExcludedFromShuffle
                        )
                    } else cur

                    var queueChanged = false
                    val updatedQueue = st.queue.map { item ->
                        val f = byId[item.track.id]
                        if (f != null &&
                            (f.isFavorite != item.track.isFavorite || f.isExcludedFromShuffle != item.track.isExcludedFromShuffle)
                        ) {
                            queueChanged = true
                            item.copy(
                                track = item.track.copy(
                                    isFavorite = f.isFavorite,
                                    isExcludedFromShuffle = f.isExcludedFromShuffle
                                )
                            )
                        } else item
                    }

                    if (updatedCur !== cur || queueChanged) {
                        st.copy(
                            currentTrack = updatedCur,
                            queue = if (queueChanged) updatedQueue else st.queue
                        )
                    } else st
                }
            }
        }
    }

    /**
     * Reflects user playback intent (playWhenReady) instead of ExoPlayer's transient
     * BUFFERING state during track switches so Play/Pause never twitches on skip.
     */
    private fun syncUiPlayingState(player: Player) {
        val uiPlaying = player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED &&
            player.playbackState != Player.STATE_IDLE
        if (_state.value.isPlaying != uiPlaying) {
            _state.update { it.copy(isPlaying = uiPlaying) }
            xyz.x91m0n.oxsong.widget.OxSongWidgetProvider.updateAll(context, _state.value)
        }
    }

    private fun flushActivePlayTimer() {
        if (playingSegmentStartElapsedMs > 0L) {
            accumulatedPlayedMs += (SystemClock.elapsedRealtime() - playingSegmentStartElapsedMs).coerceAtLeast(0L)
            playingSegmentStartElapsedMs = 0L
        }
    }

    private fun recordOutgoingSegment(isNaturalEnd: Boolean) {
        val devMode = repository.settingsStore.settings.value.devModeEnabled
        val prevTrack = trackStartedTrack ?: return
        val prevStart = trackStartedAtMs
        if (devMode || trackStartedRemote || prevStart <= 0L) return

        val segKey = "${prevTrack.id}_$prevStart"
        if (lastRecordedSegmentKey == segKey) return
        lastRecordedSegmentKey = segKey

        flushActivePlayTimer()
        val playedMs = accumulatedPlayedMs.coerceAtLeast(0L)
        val skipThresholdMs = repository.settingsStore.settings.value.skipThresholdSec * 1000L
        val wasSkipped = !isNaturalEnd && playedMs < skipThresholdMs && prevTrack.durationMs > 45_000L
        scope.launch(Dispatchers.IO) {
            repository.recordListeningEvent(prevTrack, prevStart, playedMs, wasSkipped)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                if (playingSegmentStartElapsedMs == 0L) {
                    playingSegmentStartElapsedMs = SystemClock.elapsedRealtime()
                }
            } else {
                flushActivePlayTimer()
            }
            exoPlayer?.let { syncUiPlayingState(it) }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            exoPlayer?.let { syncUiPlayingState(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = exoPlayer ?: return
            val newIdx = player.currentMediaItemIndex
            val isNaturalEnd = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            recordOutgoingSegment(isNaturalEnd = isNaturalEnd)

            val queue = _state.value.queue
            if (newIdx in queue.indices) {
                val item = queue[newIdx]
                if (_state.value.sleepTimerMode == SleepTimerMode.END_OF_TRACK && isNaturalEnd) {
                    player.pause()
                    player.volume = 1f
                    _state.update { it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepTimerRemainingSec = 0) }
                }
                if (trackStartedTrack?.id != item.track.id || trackStartedAtMs <= 0L) {
                    onTrackActive(item.track, newIdx)
                }
                if (_state.value.shuffleEnabled && _state.value.source.isWave && !item.isRemoteStream) {
                    scope.launch(Dispatchers.IO) {
                        repository.updateDeckCursor(newIdx)
                    }
                }
                emitLocalSync("TRACK", item.track, player.playWhenReady, player.currentPosition.coerceAtLeast(0L), newIdx, queue.size)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            syncUiPlayingState(player)
            if (playbackState == Player.STATE_READY) {
                val fmt = player.audioFormat
                _state.update {
                    it.copy(
                        durationMs = player.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L),
                        liveBitrateBps = fmt?.bitrate?.takeIf { b -> b > 0 } ?: 0,
                        liveSampleRateHz = fmt?.sampleRate?.takeIf { s -> s > 0 } ?: 0,
                        liveChannels = fmt?.channelCount?.takeIf { c -> c > 0 } ?: 0
                    )
                }
            }
        }
    }

    fun attachPlayer(player: ExoPlayer) {
        if (exoPlayer === player) return
        exoPlayer?.removeListener(playerListener)
        exoPlayer = player
        player.addListener(playerListener)
        player.repeatMode = mapRepeatMode(_state.value.repeatMode)
        player.playbackParameters = PlaybackParameters(_state.value.speed * syncSpeedMultiplier, _state.value.pitch)
        startTicker()
        val toRun = synchronized(pendingServiceActions) {
            val copy = pendingServiceActions.toList()
            pendingServiceActions.clear()
            copy
        }
        toRun.forEach { it.invoke() }
    }

    fun detachPlayer(player: ExoPlayer) {
        if (exoPlayer === player) {
            player.removeListener(playerListener)
            exoPlayer = null
            tickerJob?.cancel()
            tickerJob = null
        }
    }

    fun warmUpService() {
        if (controllerFuture != null || exoPlayer != null) return
        val token = SessionToken(
            context,
            ComponentName(context, OxSongPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun ensureServiceAndRun(action: () -> Unit) {
        if (exoPlayer != null) {
            action()
        } else {
            synchronized(pendingServiceActions) {
                pendingServiceActions.add(action)
            }
            warmUpService()
            runCatching {
                context.startService(Intent(context, OxSongPlaybackService::class.java))
            }
        }
    }

    private fun emitLocalSync(
        action: String,
        track: TrackEntity? = _state.value.currentTrack,
        isPlaying: Boolean = _state.value.isPlaying,
        positionMs: Long = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _positionMs.value,
        queueIndex: Int = _state.value.currentIndex,
        queueSize: Int = _state.value.queue.size
    ) {
        onLocalPlaybackAction?.invoke(
            PlaybackSyncEvent(
                action = action,
                track = track,
                isPlaying = isPlaying,
                positionMs = positionMs,
                queueIndex = queueIndex,
                queueSize = queueSize
            )
        )
    }

    fun getExactPositionMs(): Long = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _positionMs.value

    fun setSyncSpeedMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.95f, 1.05f)
        syncSpeedMultiplier = clamped
        val st = _state.value
        exoPlayer?.playbackParameters = PlaybackParameters(st.speed * clamped, st.pitch)
    }

    fun seekToFromSync(positionMs: Long) {
        val player = exoPlayer ?: return
        val target = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        player.seekTo(target)
        _positionMs.value = target
    }

    fun setPlayingFromSync(playing: Boolean) {
        val player = exoPlayer ?: return
        _state.update { it.copy(isPlaying = playing) }
        if (playing) {
            player.volume = 1f
            player.play()
        } else {
            player.pause()
        }
    }

    fun playSingleRemoteTrack(
        track: TrackEntity,
        remoteArtUrl: String?,
        rawLrc: String?,
        startPositionMs: Long,
        playImmediately: Boolean,
        sourceTitle: String
    ) {
        val item = QueueItemUi(
            track = track,
            reason = "SyncPlay",
            isRemoteStream = true,
            remoteArtUrl = remoteArtUrl,
            remoteLyrics = rawLrc
        )
        ensureServiceAndRun {
            val player = exoPlayer ?: return@ensureServiceAndRun
            recordOutgoingSegment(isNaturalEnd = false)
            _positionMs.value = startPositionMs.coerceAtLeast(0L)
            _state.update {
                it.copy(
                    queue = listOf(item),
                    currentIndex = 0,
                    currentTrack = track,
                    durationMs = track.durationMs,
                    isPlaying = playImmediately,
                    source = PlaybackSource(PlaybackSourceKind.SYNC_PLAY, sourceTitle),
                    shuffleEnabled = false,
                    abLoopA = null,
                    abLoopB = null
                )
            }
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .apply {
                    if (!remoteArtUrl.isNullOrBlank()) setArtworkUri(Uri.parse(remoteArtUrl))
                }
                .build()
            val mediaItem = MediaItem.Builder()
                .setMediaId("sync_${track.id}")
                .setUri(Uri.parse(track.contentUri))
                .setMediaMetadata(metadata)
                .build()
            player.setMediaItems(listOf(mediaItem), 0, startPositionMs.coerceAtLeast(0L))
            player.prepare()
            player.volume = 1f
            if (playImmediately) player.play() else player.pause()
            onTrackActive(track, 0)
        }
    }

    fun playQueue(
        items: List<QueueItemUi>,
        startIndex: Int = 0,
        shuffleEnabled: Boolean = false,
        source: PlaybackSource = PlaybackSource()
    ) {
        if (items.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        ensureServiceAndRun {
            val player = exoPlayer ?: return@ensureServiceAndRun
            val mediaItems = items.map { it.track.toMediaItem() }
            _positionMs.value = 0L
            if (!shuffleEnabled) unshuffledSnapshot = items
            _state.update {
                it.copy(
                    queue = items,
                    currentIndex = safeIndex,
                    currentTrack = items[safeIndex].track,
                    isPlaying = true,
                    source = source,
                    shuffleEnabled = shuffleEnabled,
                    abLoopA = null,
                    abLoopB = null
                )
            }
            player.setMediaItems(mediaItems, safeIndex, 0L)
            player.prepare()
            player.volume = 1f
            player.play()
            onTrackActive(items[safeIndex].track, safeIndex)
        }
    }

    fun playTrackFromList(
        tracks: List<TrackEntity>,
        track: TrackEntity,
        reason: String = "Библиотека",
        source: PlaybackSource = PlaybackSource(PlaybackSourceKind.LIBRARY, reason)
    ) {
        val idx = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val items = tracks.map { QueueItemUi(it, reason) }
        playQueue(items, idx, shuffleEnabled = false, source = source)
    }

    fun startShuffleDeck(
        tracks: List<TrackEntity>,
        mode: ShuffleMode = repository.settingsStore.settings.value.shuffleMode,
        persistAsLibraryDeck: Boolean = true,
        source: PlaybackSource = PlaybackSource(PlaybackSourceKind.WAVE, "Волна 0x", moodKey = "ALL")
    ) {
        if (tracks.isEmpty()) return
        scope.launch {
            repository.settingsStore.update { it.copy(shuffleMode = mode) }
            val currentId = _state.value.currentTrack?.id
            val demoteIds = if (source.isWave && repository.settingsStore.settings.value.demoteChronicSkipsInWave) {
                chronicSkipIdsProvider()
            } else {
                emptySet()
            }
            val queueItems = if (persistAsLibraryDeck) {
                val (_, entries) = repository.dealNewDeck(
                    mode = mode,
                    tracksOverride = tracks,
                    lastPlayedTrackId = currentId,
                    chronicSkipTrackIds = demoteIds
                )
                val byId = tracks.associateBy { it.id }
                entries.mapNotNull { entry ->
                    byId[entry.trackId]?.let { QueueItemUi(it, entry.reason) }
                }
            } else {
                val dealt = repository.shuffleEngine.dealDeck(
                    tracks = tracks,
                    mode = mode,
                    lastPlayedTrackId = currentId,
                    chronicSkipTrackIds = demoteIds
                )
                val byId = tracks.associateBy { it.id }
                dealt.entries.mapNotNull { entry ->
                    byId[entry.trackId]?.let { QueueItemUi(it, entry.reason) }
                }
            }
            playQueue(queueItems, 0, shuffleEnabled = true, source = source)
        }
    }

    fun startArtistWave(allTracks: List<TrackEntity>, seedTrack: TrackEntity) {
        if (allTracks.isEmpty()) return
        val primary = xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine.normalizePrimaryArtist(seedTrack.artist)
        val sameArtist = allTracks.filter {
            it.id != seedTrack.id &&
                xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine.normalizePrimaryArtist(it.artist) == primary
        }
        val others = allTracks.filter {
            it.id != seedTrack.id &&
                xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine.normalizePrimaryArtist(it.artist) != primary
        }
        val dealtSame = repository.shuffleEngine.dealDeck(sameArtist, ShuffleMode.TRUE_CSPRNG_DECK)
        val dealtRest = repository.shuffleEngine.dealDeck(others, ShuffleMode.ANTI_CLUMP_FAIR)
        val byId = allTracks.associateBy { it.id }

        val queue = buildList {
            add(QueueItemUi(seedTrack, "Волна · старт"))
            dealtSame.entries.forEach { e ->
                byId[e.trackId]?.let { add(QueueItemUi(it, "Тот же артист")) }
            }
            dealtRest.entries.forEach { e ->
                byId[e.trackId]?.let { add(QueueItemUi(it, "Анти-кластер")) }
            }
        }
        playQueue(
            items = queue,
            startIndex = 0,
            shuffleEnabled = true,
            source = PlaybackSource(PlaybackSourceKind.WAVE, "Волна · ${seedTrack.artist}")
        )
    }

    /**
     * Live in-place Shuffle toggle: keeps the currently playing track uninterrupted while
     * shuffling all upcoming tracks using the active ShuffleMode (or restoring original order).
     */
    fun toggleShuffleInPlace() {
        val player = exoPlayer ?: return
        val cur = _state.value
        val currentItem = cur.queue.getOrNull(cur.currentIndex) ?: return
        val nextEnabled = !cur.shuffleEnabled

        if (nextEnabled) {
            if (unshuffledSnapshot.isEmpty()) unshuffledSnapshot = cur.queue
            val restTracks = cur.queue.filterIndexed { idx, _ -> idx != cur.currentIndex }.map { it.track }
            val dealt = repository.shuffleEngine.dealDeck(
                tracks = restTracks,
                mode = repository.settingsStore.settings.value.shuffleMode,
                lastPlayedTrackId = currentItem.track.id
            )
            val byId = restTracks.associateBy { it.id }
            val shuffledRest = dealt.entries.mapNotNull { e -> byId[e.trackId]?.let { QueueItemUi(it, e.reason) } }
            val newQueue = listOf(currentItem) + shuffledRest

            // Replace items around current track WITHOUT interrupting playback
            val curIdx = player.currentMediaItemIndex
            if (curIdx > 0) player.removeMediaItems(0, curIdx)
            val afterCount = player.mediaItemCount - 1
            if (afterCount > 0) player.removeMediaItems(1, 1 + afterCount)
            player.addMediaItems(shuffledRest.map { it.track.toMediaItem() })

            _state.update { it.copy(queue = newQueue, currentIndex = 0, shuffleEnabled = true) }
        } else {
            val base = unshuffledSnapshot.ifEmpty { cur.queue }
            val newIdx = base.indexOfFirst { it.track.id == currentItem.track.id }.coerceAtLeast(0)
            val before = base.subList(0, newIdx)
            val after = base.subList((newIdx + 1).coerceAtMost(base.size), base.size)

            val curIdx = player.currentMediaItemIndex
            if (curIdx > 0) player.removeMediaItems(0, curIdx)
            val afterCount = player.mediaItemCount - 1
            if (afterCount > 0) player.removeMediaItems(1, 1 + afterCount)
            if (before.isNotEmpty()) player.addMediaItems(0, before.map { it.track.toMediaItem() })
            if (after.isNotEmpty()) player.addMediaItems(after.map { it.track.toMediaItem() })

            _state.update { it.copy(queue = base, currentIndex = newIdx, shuffleEnabled = false) }
        }
    }

    fun startMoodWave(allTracks: List<TrackEntity>, moodKey: String) {
        if (allTracks.isEmpty()) return
        val filtered = when (moodKey) {
            "FLAC" -> allTracks.filter { it.isLossless }
            "FORGOTTEN" -> allTracks.filter { it.playCount == 0 }.ifEmpty { allTracks }
            "CALM" -> allTracks.filter { it.durationMs >= 195_000L }.ifEmpty { allTracks }
            "ENERGETIC" -> allTracks.filter { it.durationMs in 60_000L..195_000L }.ifEmpty { allTracks }
            "NIGHT" -> allTracks.filter { it.playCount >= 1 || it.isFavorite }.ifEmpty { allTracks }
            else -> allTracks
        }
        val mode = if (moodKey == "FORGOTTEN") ShuffleMode.FORGOTTEN_GEMS else ShuffleMode.ANTI_CLUMP_FAIR
        val moodTitle = when (moodKey) {
            "FLAC" -> "Волна · Только FLAC"
            "CALM" -> "Волна · Спокойное"
            "ENERGETIC" -> "Волна · Бодрое"
            "NIGHT" -> "Волна · Ночное"
            "FORGOTTEN" -> "Волна · Давно не слушал"
            else -> "Волна 0x"
        }
        startShuffleDeck(
            tracks = filtered,
            mode = mode,
            persistAsLibraryDeck = moodKey == "ALL",
            source = PlaybackSource(PlaybackSourceKind.WAVE, moodTitle, moodKey = moodKey)
        )
    }

    fun stopAndClear() {
        trackLoadJob?.cancel()
        trackLoadJob = null
        trackStartedTrack = null
        trackStartedAtMs = 0L
        exoPlayer?.pause()
        exoPlayer?.clearMediaItems()
        _positionMs.value = 0L
        _state.update {
            it.copy(
                currentTrack = null,
                currentIndex = -1,
                queue = emptyList(),
                isPlaying = false,
                durationMs = 0L,
                source = PlaybackSource(),
                abLoopA = null,
                abLoopB = null,
                lyrics = emptyList(),
                lyricsLoading = false
            )
        }
        xyz.x91m0n.oxsong.widget.OxSongWidgetProvider.updateAll(context, _state.value)
    }

    fun playNextInQueue(track: TrackEntity) {
        val player = exoPlayer ?: return
        val queue = _state.value.queue.toMutableList()
        if (queue.isEmpty()) {
            playQueue(listOf(QueueItemUi(track, "Далее")), 0, shuffleEnabled = false)
            return
        }
        val insertIdx = (_state.value.currentIndex + 1).coerceIn(0, queue.size)
        queue.add(insertIdx, QueueItemUi(track, "Вручную: далее"))
        player.addMediaItem(insertIdx, track.toMediaItem())
        _state.update { it.copy(queue = queue) }
    }

    fun addToQueue(track: TrackEntity) {
        val player = exoPlayer ?: return
        val queue = _state.value.queue.toMutableList()
        if (queue.isEmpty()) {
            playQueue(listOf(QueueItemUi(track, "Очередь")), 0, shuffleEnabled = false)
            return
        }
        queue.add(QueueItemUi(track, "Добавлен вручную"))
        player.addMediaItem(track.toMediaItem())
        _state.update { it.copy(queue = queue) }
    }

    fun jumpToQueueIndex(index: Int) {
        val player = exoPlayer ?: return
        val queue = _state.value.queue
        if (index !in queue.indices) return
        recordOutgoingSegment(isNaturalEnd = false)
        _state.update { it.copy(isPlaying = true) }
        player.seekToDefaultPosition(index)
        player.play()
        onTrackActive(queue[index].track, index)
        emitLocalSync("TRACK", queue[index].track, true, 0L, index, queue.size)
    }

    fun removeFromQueue(index: Int) {
        val player = exoPlayer ?: return
        val queue = _state.value.queue.toMutableList()
        if (index !in queue.indices) return
        queue.removeAt(index)
        player.removeMediaItem(index)
        val newCur = player.currentMediaItemIndex.coerceIn(-1, queue.lastIndex)
        _state.update {
            it.copy(
                queue = queue,
                currentIndex = newCur,
                currentTrack = queue.getOrNull(newCur)?.track
            )
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        val willPlay = !player.playWhenReady
        _state.update { it.copy(isPlaying = willPlay) }
        if (!willPlay) {
            player.pause()
        } else {
            player.volume = 1f
            player.play()
        }
        emitLocalSync(
            action = if (willPlay) "PLAY" else "PAUSE",
            isPlaying = willPlay,
            positionMs = player.currentPosition.coerceAtLeast(0L)
        )
    }

    fun next() {
        val player = exoPlayer ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        } else if (player.mediaItemCount > 0) {
            player.seekToDefaultPosition(0)
        }
    }

    fun previous() {
        val player = exoPlayer ?: return
        if (player.currentPosition > 3_500L) {
            player.seekTo(0L)
            _positionMs.value = 0L
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else if (player.mediaItemCount > 0) {
            player.seekToDefaultPosition(player.mediaItemCount - 1)
        }
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val target = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        player.seekTo(target)
        _positionMs.value = target
        emitLocalSync(action = "SEEK", positionMs = target)
    }

    fun cycleRepeatMode() {
        val nextMode = when (_state.value.repeatMode) {
            RepeatModeUi.OFF -> RepeatModeUi.ALL
            RepeatModeUi.ALL -> RepeatModeUi.ONE
            RepeatModeUi.ONE -> RepeatModeUi.OFF
        }
        exoPlayer?.repeatMode = mapRepeatMode(nextMode)
        _state.update { it.copy(repeatMode = nextMode) }
    }

    fun setSpeedAndPitch(speed: Float, pitch: Float) {
        val s = speed.coerceIn(0.5f, 2.0f)
        val p = pitch.coerceIn(0.5f, 2.0f)
        exoPlayer?.playbackParameters = PlaybackParameters(s * syncSpeedMultiplier, p)
        _state.update { it.copy(speed = s, pitch = p) }
    }

    fun cycleAbLoop() {
        val cur = _state.value
        val pos = _positionMs.value
        when {
            cur.abLoopA == null -> _state.update { it.copy(abLoopA = pos, abLoopB = null) }
            cur.abLoopB == null -> {
                val a = cur.abLoopA
                if (pos > a + 800L) {
                    _state.update { it.copy(abLoopB = pos) }
                } else {
                    val autoB = (a + 10_000L).coerceAtMost(cur.durationMs.coerceAtLeast(a + 1000L))
                    _state.update { it.copy(abLoopB = autoB) }
                }
            }
            else -> _state.update { it.copy(abLoopA = null, abLoopB = null) }
        }
    }

    fun clearAbLoop() {
        _state.update { it.copy(abLoopA = null, abLoopB = null) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            exoPlayer?.volume = 1f
            _state.update { it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepTimerRemainingSec = 0) }
        } else {
            _state.update {
                it.copy(
                    sleepTimerMode = SleepTimerMode.MINUTES,
                    sleepTimerRemainingSec = minutes * 60
                )
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        _state.update { it.copy(sleepTimerMode = SleepTimerMode.END_OF_TRACK, sleepTimerRemainingSec = 0) }
    }

    fun toggleCurrentFavorite() {
        val track = _state.value.currentTrack ?: return
        val newFav = !track.isFavorite
        _state.update { it.copy(currentTrack = track.copy(isFavorite = newFav)) }
        scope.launch(Dispatchers.IO) {
            repository.setFavorite(track.id, newFav)
        }
    }

    fun refreshLyricsForCurrent(forceOnline: Boolean = false) {
        val track = _state.value.currentTrack ?: return
        _state.update { it.copy(lyricsLoading = true) }
        scope.launch(Dispatchers.IO) {
            val fresh = repository.db.trackDao().getById(track.id) ?: track
            val lines = repository.loadLyrics(fresh, allowOnline = true, forceOnline = forceOnline)
            _state.update { st ->
                if (st.currentTrack?.id == track.id) {
                    st.copy(lyrics = lines, lyricsLoading = false)
                } else st
            }
        }
    }

    fun loadEqProfileForDevice(deviceKey: String, deviceLabel: String) {
        scope.launch(Dispatchers.IO) {
            val saved = repository.getEqProfile(deviceKey)
            val enabled = saved?.enabled ?: false
            val preamp = saved?.preampDb ?: 0f
            val bands = repository.decodeBands(saved?.bandsJson)
            val preset = saved?.presetName ?: "Flat"
            _state.update {
                it.copy(
                    eqEnabled = enabled,
                    eqPreampDb = preamp,
                    eqBands = bands,
                    eqPresetName = preset,
                    activeDeviceKey = deviceKey,
                    activeDeviceLabel = deviceLabel
                )
            }
            pushDspParams(enabled, preamp, bands)
        }
    }

    fun updateEq(
        enabled: Boolean = _state.value.eqEnabled,
        preampDb: Float = _state.value.eqPreampDb,
        bands: List<Float> = _state.value.eqBands,
        presetName: String = _state.value.eqPresetName,
        deviceKey: String = _state.value.activeDeviceKey,
        deviceLabel: String = _state.value.activeDeviceLabel
    ) {
        _state.update {
            it.copy(
                eqEnabled = enabled,
                eqPreampDb = preampDb,
                eqBands = bands,
                eqPresetName = presetName
            )
        }
        pushDspParams(enabled, preampDb, bands)
        scope.launch(Dispatchers.IO) {
            repository.saveEqProfile(deviceKey, deviceLabel, enabled, preampDb, bands, presetName)
        }
    }

    private fun pushDspParams(enabled: Boolean, preampDb: Float, bands: List<Float>) {
        val rgDb = currentReplayGainDb()
        eqProcessor.updateParams(
            EqDspParams(
                enabled = enabled,
                preampDb = preampDb,
                replayGainDb = rgDb,
                bandGainsDb = bands.toFloatArray()
            )
        )
    }

    private fun applyReplayGainForCurrent() {
        val s = _state.value
        pushDspParams(s.eqEnabled, s.eqPreampDb, s.eqBands)
    }

    private fun onTrackActive(track: TrackEntity, index: Int) {
        val activeItem = _state.value.queue.getOrNull(index)
        val isRemote = activeItem?.isRemoteStream == true || track.contentUri.startsWith("http")

        trackStartedTrack = track
        trackStartedRemote = isRemote
        trackStartedAtMs = System.currentTimeMillis()
        accumulatedPlayedMs = 0L
        playingSegmentStartElapsedMs = if (exoPlayer?.isPlaying == true) SystemClock.elapsedRealtime() else 0L
        _positionMs.value = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L

        val initialLyrics = if (isRemote) {
            activeItem?.remoteLyrics?.takeIf { it.isNotBlank() }?.let { LrcParser.parse(it) }.orEmpty()
        } else {
            emptyList()
        }

        _state.update {
            it.copy(
                currentTrack = track,
                currentIndex = index,
                durationMs = track.durationMs,
                abLoopA = null,
                abLoopB = null,
                lyrics = initialLyrics,
                lyricsLoading = false
            )
        }
        applyReplayGainForCurrent()

        trackLoadJob?.cancel()
        if (isRemote) {
            xyz.x91m0n.oxsong.widget.OxSongWidgetProvider.updateAll(context, _state.value)
            return
        }

        trackLoadJob = scope.launch(Dispatchers.IO) {
            val qNow = _state.value.queue
            // Immediately preload next 5 + previous 2 album covers (720px + 160px) via MediaStore thumbnail cache
            val windowTracks = buildList {
                for (delta in listOf(0, 1, 2, 3, 4, 5, -1, -2)) {
                    qNow.getOrNull(index + delta)?.track?.let { add(it) }
                }
            }
            preloadWindow(windowTracks)

            delay(220L)

            val fresh = if (!track.detailsProbed) {
                repository.probeTrack(track)
                repository.db.trackDao().getById(track.id) ?: track
            } else track

            val bars = if (repository.settingsStore.settings.value.showWaveformSeekbar) {
                repository.getOrExtractWaveform(fresh)
            } else null

            if (bars != null) {
                _waveformBars.value = bars
            }

            _state.update { st ->
                if (st.currentTrack?.id == track.id) {
                    st.copy(
                        currentTrack = fresh,
                        lyricsLoading = true
                    )
                } else st
            }

            // Load current track lyrics (local -> Room cache -> LRCLIB)
            val lines = repository.loadLyrics(fresh, allowOnline = true)
            _state.update { st ->
                if (st.currentTrack?.id == track.id) {
                    st.copy(lyrics = lines, lyricsLoading = false)
                } else st
            }
            xyz.x91m0n.oxsong.widget.OxSongWidgetProvider.updateAll(context, _state.value)

            // Background lookahead: prefetch artist photos (next 3) and lyrics (next 2)
            for (delta in 1..3) {
                qNow.getOrNull(index + delta)?.track?.let { upcoming ->
                    repository.fetchAndCacheArtistPhoto(upcoming.artist)
                    if (delta <= 2 && upcoming.embeddedLyrics.isNullOrBlank()) {
                        repository.loadLyrics(upcoming, allowOnline = true)
                    }
                }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var sleepTickAccum = 0
            while (isActive) {
                val player = exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val st = _state.value
                    val dur = player.duration.takeIf { it > 0L } ?: st.durationMs

                    if (pos != _positionMs.value) {
                        _positionMs.value = pos
                    }

                    // A-B Loop enforcement
                    val loopA = st.abLoopA
                    val loopB = st.abLoopB
                    if (loopA != null && loopB != null && pos >= loopB) {
                        player.seekTo(loopA)
                        _positionMs.value = loopA
                    }

                    // Crossfade volume ramp
                    val crossfadeSec = repository.settingsStore.settings.value.crossfadeSec
                    if (crossfadeSec > 0 && st.isPlaying && dur > crossfadeSec * 2000L &&
                        st.sleepTimerMode != SleepTimerMode.MINUTES
                    ) {
                        val remainingMs = dur - pos
                        val fadeMs = crossfadeSec * 1000L
                        val vol = when {
                            remainingMs in 0..fadeMs -> (remainingMs.toFloat() / fadeMs).coerceIn(0.08f, 1f)
                            pos in 0..1200L -> (pos.toFloat() / 1200f).coerceIn(0.15f, 1f)
                            else -> 1f
                        }
                        if (kotlin.math.abs(vol - lastBaseVolume) > 0.02f) {
                            lastBaseVolume = vol
                            player.volume = vol
                        }
                    }

                    // Sleep timer countdown
                    sleepTickAccum += 200
                    if (st.sleepTimerMode == SleepTimerMode.MINUTES && sleepTickAccum >= 1000) {
                        sleepTickAccum = 0
                        val nextSec = (st.sleepTimerRemainingSec - 1).coerceAtLeast(0)
                        if (nextSec <= 0) {
                            player.pause()
                            player.volume = 1f
                            _state.update { it.copy(sleepTimerMode = SleepTimerMode.OFF, sleepTimerRemainingSec = 0) }
                        } else {
                            if (nextSec <= 15) {
                                player.volume = (nextSec / 15f).coerceIn(0.05f, 1f)
                            }
                            _state.update { it.copy(sleepTimerRemainingSec = nextSec) }
                        }
                    }

                    if (dur != st.durationMs && dur > 0L) {
                        _state.update { it.copy(durationMs = dur) }
                    }
                }
                delay(200L)
            }
        }
    }

    private fun currentReplayGainDb(): Float {
        val track = _state.value.currentTrack ?: return 0f
        return when (repository.settingsStore.settings.value.replayGainMode) {
            ReplayGainMode.OFF -> 0f
            ReplayGainMode.TRACK -> track.replayGainTrackDb ?: 0f
            ReplayGainMode.ALBUM -> track.replayGainAlbumDb ?: track.replayGainTrackDb ?: 0f
        }
    }

    private fun mapRepeatMode(mode: RepeatModeUi): Int = when (mode) {
        RepeatModeUi.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeUi.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeUi.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun TrackEntity.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(Uri.parse(albumArtUri))
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
