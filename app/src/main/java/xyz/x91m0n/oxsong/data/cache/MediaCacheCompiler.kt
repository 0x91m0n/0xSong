package xyz.x91m0n.oxsong.data.cache

import android.content.Context
import androidx.compose.runtime.Immutable
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.data.scanner.MediaStoreThumbnailFetcher
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

@Immutable
data class CacheCompileOptions(
    val probeMetadata: Boolean = true,
    val compileCovers: Boolean = true,
    val fetchArtistPhotos: Boolean = true,
    val fetchLyrics: Boolean = true
)

@Immutable
data class CacheHealthSnapshot(
    val totalTracks: Int = 0,
    val probedTracks: Int = 0,
    val compiledCoverTracks: Int = 0,
    val uniqueArtists: Int = 0,
    val cachedArtists: Int = 0,
    val cachedLyricsTracks: Int = 0,
    val diskCacheBytes: Long = 0L
) {
    val uncompiledCoverTracks: Int
        get() = (totalTracks - compiledCoverTracks).coerceAtLeast(0)
}

@Immutable
data class CacheCompileState(
    val isRunning: Boolean = false,
    val isCompleted: Boolean = false,
    val wasCancelled: Boolean = false,
    val stageIndex: Int = 0,
    val stageCount: Int = 0,
    val stageTitle: String = "",
    val done: Int = 0,
    val total: Int = 0,
    val currentLabel: String = "",
    val itemsPerSec: Float = 0f,
    val etaSec: Int = 0,
    val health: CacheHealthSnapshot = CacheHealthSnapshot()
) {
    val progressFraction: Float
        get() = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Shader-style pre-compiler for media metadata, persistent cover thumbnails (160px + 720px),
 * Deezer artist portraits, and LRCLIB synced lyrics. Lives in Application scope across navigation.
 */
class MediaCacheCompiler(
    private val context: Context,
    private val repository: MusicRepository,
    private val imageLoader: ImageLoader
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var compileJob: Job? = null

    private val _state = MutableStateFlow(CacheCompileState())
    val state: StateFlow<CacheCompileState> = _state.asStateFlow()

    fun refreshHealth(tracks: List<TrackEntity>, artistCacheCount: Int) {
        scope.launch {
            val snapshot = computeHealth(tracks, artistCacheCount)
            _state.update { it.copy(health = snapshot) }
        }
    }

    private fun computeHealth(tracks: List<TrackEntity>, artistCacheCount: Int): CacheHealthSnapshot {
        val total = tracks.size
        val probed = tracks.count { it.detailsProbed }
        val compiledCovers = MediaStoreThumbnailFetcher.countCompiledTracks(context, tracks)
        val uniqueArtists = xyz.x91m0n.oxsong.domain.artists.ArtistParser.groupTracksByArtist(tracks).size
        val cachedLyrics = tracks.count { !it.embeddedLyrics.isNullOrBlank() }
        val diskBytes = MediaStoreThumbnailFetcher.compiledCacheBytes(context)
        return CacheHealthSnapshot(
            totalTracks = total,
            probedTracks = probed,
            compiledCoverTracks = compiledCovers,
            uniqueArtists = uniqueArtists,
            cachedArtists = artistCacheCount.coerceAtMost(uniqueArtists),
            cachedLyricsTracks = cachedLyrics,
            diskCacheBytes = diskBytes
        )
    }

    fun startCompilation(tracks: List<TrackEntity>, options: CacheCompileOptions) {
        if (_state.value.isRunning || tracks.isEmpty()) return

        val stages = buildList {
            if (options.probeMetadata) add("Метаданные и FLAC")
            if (options.compileCovers) add("Обложки 160px + 720px")
            if (options.fetchArtistPhotos) add("Фото артистов Deezer")
            if (options.fetchLyrics) add("Тексты песен LRCLIB")
        }
        if (stages.isEmpty()) return

        compileJob = scope.launch {
            val startWall = System.currentTimeMillis()
            val lastEmitMs = java.util.concurrent.atomic.AtomicLong(0L)
            var currentStage = 0

            val unprobed = if (options.probeMetadata) tracks.filter { !it.detailsProbed } else emptyList()
            val coverTargets = if (options.compileCovers) tracks else emptyList()
            val artistTargets = if (options.fetchArtistPhotos) {
                xyz.x91m0n.oxsong.domain.artists.ArtistParser.groupTracksByArtist(tracks).map { it.displayName }
            } else emptyList()
            val lyricTargets = if (options.fetchLyrics) tracks.filter { it.embeddedLyrics.isNullOrBlank() } else emptyList()

            val grandTotal = (unprobed.size + coverTargets.size + artistTargets.size + lyricTargets.size).coerceAtLeast(1)
            val globalDone = AtomicInteger(0)

            fun emitProgress(stageIdx: Int, stageName: String, label: String, force: Boolean = false) {
                val now = System.currentTimeMillis()
                val prev = lastEmitMs.get()
                if (!force && now - prev < 60L) return
                lastEmitMs.set(now)
                val done = globalDone.get().coerceAtMost(grandTotal)
                val elapsedSec = ((now - startWall) / 1000f).coerceAtLeast(0.25f)
                val speed = done / elapsedSec
                val remaining = (grandTotal - done).coerceAtLeast(0)
                val eta = if (speed > 0.05f) (remaining / speed).roundToInt() else 0
                _state.update {
                    it.copy(
                        isRunning = true,
                        isCompleted = false,
                        wasCancelled = false,
                        stageIndex = stageIdx,
                        stageCount = stages.size,
                        stageTitle = stageName,
                        done = done,
                        total = grandTotal,
                        currentLabel = label,
                        itemsPerSec = speed,
                        etaSec = eta
                    )
                }
            }

            try {
                // Stage 1: FLAC / Metadata probing
                if (options.probeMetadata) {
                    currentStage++
                    emitProgress(currentStage, "Метаданные и FLAC", "Проверка ${unprobed.size} файлов…", force = true)
                    var batchCount = 0
                    while (true) {
                        val probed = repository.probePendingBatch(40)
                        if (probed <= 0) break
                        batchCount += probed
                        globalDone.addAndGet(probed)
                        emitProgress(currentStage, "Метаданные и FLAC", "Обработано $batchCount из ${unprobed.size}")
                    }
                }

                // Stage 2: Persistent disk compilation of 160px + 720px cover JPEGs
                if (options.compileCovers) {
                    currentStage++
                    emitProgress(currentStage, "Обложки 160px + 720px", "Подготовка ${coverTargets.size} обложек…", force = true)
                    val sem = Semaphore(4)
                    coroutineScope {
                        coverTargets.map { track ->
                            launch {
                                sem.withPermit {
                                    MediaStoreThumbnailFetcher.compileToDisk(context, track.contentUri, track.albumArtUri, 160)
                                    MediaStoreThumbnailFetcher.compileToDisk(context, track.contentUri, track.albumArtUri, 720)
                                    globalDone.incrementAndGet()
                                    emitProgress(currentStage, "Обложки 160px + 720px", track.title)
                                }
                            }
                        }.joinAll()
                    }
                }

                // Stage 3: Deezer artist portraits + Coil disk warm-up
                if (options.fetchArtistPhotos) {
                    currentStage++
                    emitProgress(currentStage, "Фото артистов Deezer", "Загрузка ${artistTargets.size} артистов…", force = true)
                    val sem = Semaphore(4)
                    coroutineScope {
                        artistTargets.map { artist ->
                            launch {
                                sem.withPermit {
                                    val url = repository.fetchAndCacheArtistPhoto(artist)
                                    if (!url.isNullOrBlank()) {
                                        val req = ImageRequest.Builder(context)
                                            .data(url)
                                            .size(160, 160)
                                            .allowRgb565(true)
                                            .memoryCacheKey("artist_$url")
                                            .diskCacheKey("artist_$url")
                                            .build()
                                        imageLoader.enqueue(req)
                                    }
                                    globalDone.incrementAndGet()
                                    emitProgress(currentStage, "Фото артистов Deezer", artist)
                                    delay(35L)
                                }
                            }
                        }.joinAll()
                    }
                }

                // Stage 4: LRCLIB synced lyrics
                if (options.fetchLyrics) {
                    currentStage++
                    emitProgress(currentStage, "Тексты песен LRCLIB", "Поиск ${lyricTargets.size} текстов…", force = true)
                    val sem = Semaphore(3)
                    coroutineScope {
                        lyricTargets.map { track ->
                            launch {
                                sem.withPermit {
                                    repository.loadLyrics(track, allowOnline = true, forceOnline = false)
                                    globalDone.incrementAndGet()
                                    emitProgress(currentStage, "Тексты песен LRCLIB", "${track.artist} — ${track.title}")
                                    delay(75L)
                                }
                            }
                        }.joinAll()
                    }
                }

                val freshTracks = repository.db.trackDao().getAll()
                val freshArtistCount = repository.db.artistCacheDao().getAllCountSafe()
                val health = computeHealth(freshTracks, freshArtistCount)
                _state.update {
                    it.copy(
                        isRunning = false,
                        isCompleted = true,
                        wasCancelled = false,
                        done = grandTotal,
                        total = grandTotal,
                        currentLabel = "Готово! Кэш полностью скомпилирован.",
                        etaSec = 0,
                        health = health
                    )
                }
            } catch (_: CancellationException) {
                val freshTracks = runCatching { repository.db.trackDao().getAll() }.getOrDefault(tracks)
                val freshArtistCount = runCatching { repository.db.artistCacheDao().getAllCountSafe() }.getOrDefault(_state.value.health.cachedArtists)
                val health = computeHealth(freshTracks, freshArtistCount)
                _state.update {
                    it.copy(
                        isRunning = false,
                        isCompleted = false,
                        wasCancelled = true,
                        currentLabel = "Остановлено пользователем",
                        health = health
                    )
                }
            }
        }
    }

    fun cancel() {
        compileJob?.cancel()
        compileJob = null
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearCoverCache(tracks: List<TrackEntity>, artistCacheCount: Int) {
        scope.launch {
            cancel()
            MediaStoreThumbnailFetcher.clearCompiledCache(context)
            runCatching { imageLoader.memoryCache?.clear() }
            runCatching { imageLoader.diskCache?.clear() }
            val health = computeHealth(tracks, artistCacheCount)
            _state.update {
                it.copy(
                    isRunning = false,
                    isCompleted = false,
                    wasCancelled = false,
                    currentLabel = "Кэш обложек очищен",
                    done = 0,
                    total = 0,
                    health = health
                )
            }
        }
    }
}

private suspend fun xyz.x91m0n.oxsong.data.db.ArtistCacheDao.getAllCountSafe(): Int {
    return runCatching { observeAll().first().size }.getOrDefault(0)
}
