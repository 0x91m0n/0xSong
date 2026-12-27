package xyz.x91m0n.oxsong

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import xyz.x91m0n.oxsong.data.cache.MediaCacheCompiler
import xyz.x91m0n.oxsong.data.db.OxSongDatabase
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.p2p.P2pTransferManager
import xyz.x91m0n.oxsong.data.prefs.SettingsStore
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.data.scanner.MediaStoreScanner
import xyz.x91m0n.oxsong.data.scanner.MediaStoreThumbnailFetcher
import xyz.x91m0n.oxsong.data.scanner.TrackThumbKey
import xyz.x91m0n.oxsong.data.scanner.WaveformExtractor
import xyz.x91m0n.oxsong.playback.PlaybackController
import xyz.x91m0n.oxsong.playback.dsp.AudioDeviceMonitor
import xyz.x91m0n.oxsong.playback.dsp.TenBandEqAudioProcessor
import xyz.x91m0n.oxsong.playback.sync.SyncPlayController

class OxSongApp : Application(), ImageLoaderFactory {
    lateinit var database: OxSongDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var repository: MusicRepository
        private set
    lateinit var playbackController: PlaybackController
        private set
    lateinit var deviceMonitor: AudioDeviceMonitor
        private set
    lateinit var sharedImageLoader: ImageLoader
        private set
    lateinit var cacheCompiler: MediaCacheCompiler
        private set
    lateinit var p2pTransferManager: P2pTransferManager
        private set
    lateinit var syncPlayController: SyncPlayController
        private set

    override fun onCreate() {
        super.onCreate()
        sharedImageLoader = buildImageLoader()
        database = OxSongDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        val scanner = MediaStoreScanner(this, database.trackDao())
        val waveformExtractor = WaveformExtractor(this, database.waveformDao())
        repository = MusicRepository(
            db = database,
            scanner = scanner,
            waveformExtractor = waveformExtractor,
            settingsStore = settingsStore
        )
        deviceMonitor = AudioDeviceMonitor(this).also { it.start() }
        val eqProcessor = TenBandEqAudioProcessor()
        playbackController = PlaybackController(
            context = this,
            repository = repository,
            eqProcessor = eqProcessor,
            deviceMonitor = deviceMonitor,
            preloadWindow = ::preloadTrackWindow
        )
        cacheCompiler = MediaCacheCompiler(
            context = this,
            repository = repository,
            imageLoader = sharedImageLoader
        )
        p2pTransferManager = P2pTransferManager(
            context = this,
            repository = repository
        )
        syncPlayController = SyncPlayController(
            context = this,
            repository = repository,
            playbackController = playbackController,
            p2pManager = p2pTransferManager
        )
    }

    override fun newImageLoader(): ImageLoader = sharedImageLoader

    private fun buildImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(MediaStoreThumbnailFetcher.Factory(this@OxSongApp))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.35)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_art_cache"))
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }

    /**
     * Preloads BOTH crisp Now Playing covers (720px) and list thumbs (160px) using the
     * OS MediaStore thumbnail cache so swiping through 5+ upcoming tracks is instantaneous.
     */
    fun preloadTrackWindow(tracks: List<TrackEntity>) {
        tracks.distinctBy { it.id }.forEach { track ->
            val bigKey = TrackThumbKey(track.contentUri, track.albumArtUri, 720)
            sharedImageLoader.enqueue(
                ImageRequest.Builder(this)
                    .data(bigKey)
                    .memoryCacheKey("thumb_${track.id}_720")
                    .diskCacheKey("thumb_${track.id}_720")
                    .build()
            )
            val smallKey = TrackThumbKey(track.contentUri, track.albumArtUri, 160)
            sharedImageLoader.enqueue(
                ImageRequest.Builder(this)
                    .data(smallKey)
                    .memoryCacheKey("thumb_${track.id}_160")
                    .diskCacheKey("thumb_${track.id}_160")
                    .build()
            )
        }
    }
}
