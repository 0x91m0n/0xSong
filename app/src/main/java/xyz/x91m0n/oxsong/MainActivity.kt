package xyz.x91m0n.oxsong

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.palette.graphics.Palette
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.importer.OtoPlaylistImporter
import xyz.x91m0n.oxsong.data.importer.PlaylistImportReport
import xyz.x91m0n.oxsong.data.prefs.PlayerOpenStyle
import xyz.x91m0n.oxsong.data.prefs.SnowfallMode
import xyz.x91m0n.oxsong.data.prefs.UiMode
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.domain.artists.ArtistParser
import xyz.x91m0n.oxsong.domain.mixes.AudioDnaReport
import xyz.x91m0n.oxsong.domain.mixes.SmartMix
import xyz.x91m0n.oxsong.domain.mixes.SmartMixEngine
import xyz.x91m0n.oxsong.domain.mixes.YearReviewReport
import xyz.x91m0n.oxsong.playback.PlaybackSource
import xyz.x91m0n.oxsong.playback.PlaybackSourceKind
import xyz.x91m0n.oxsong.playback.sync.SyncPlayRole
import xyz.x91m0n.oxsong.ui.components.HeroCoverFlightOverlay
import xyz.x91m0n.oxsong.ui.components.MiniPlayer
import xyz.x91m0n.oxsong.ui.components.MotionPresets
import xyz.x91m0n.oxsong.ui.components.NewYearGarland
import xyz.x91m0n.oxsong.ui.components.OxSongDrawerContent
import xyz.x91m0n.oxsong.ui.components.StreamInspectorSheet
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.screens.AnimationLabScreen
import xyz.x91m0n.oxsong.ui.screens.ArtistDetailScreen
import xyz.x91m0n.oxsong.ui.screens.CacheCompilerScreen
import xyz.x91m0n.oxsong.ui.screens.CollectionHubScreen
import xyz.x91m0n.oxsong.ui.screens.EqualizerScreen
import xyz.x91m0n.oxsong.ui.screens.FavoritesScreen
import xyz.x91m0n.oxsong.ui.screens.FolderSourcesScreen
import xyz.x91m0n.oxsong.ui.screens.HomeScreen
import xyz.x91m0n.oxsong.ui.screens.LyricsEditorScreen
import xyz.x91m0n.oxsong.ui.screens.NowPlayingScreen
import xyz.x91m0n.oxsong.ui.screens.P2pSyncScreen
import xyz.x91m0n.oxsong.ui.screens.PlaylistDetailScreen
import xyz.x91m0n.oxsong.ui.screens.QueueScreen
import xyz.x91m0n.oxsong.ui.screens.SettingsScreen
import xyz.x91m0n.oxsong.ui.screens.ShuffleLabScreen
import xyz.x91m0n.oxsong.ui.screens.StatsScreen
import xyz.x91m0n.oxsong.ui.screens.ThemesScreen
import xyz.x91m0n.oxsong.ui.screens.TracksScreen
import xyz.x91m0n.oxsong.ui.screens.YearReviewScreen
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxSongTheme
import xyz.x91m0n.oxsong.ui.theme.paletteFor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OxSongApp
        setContent { OxSongRoot(app) }
    }

    override fun onStart() {
        super.onStart()
        (application as OxSongApp).playbackController.warmUpService()
    }
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val BOTTOM_TABS = listOf(
    BottomTab("home", "Волна", Icons.Default.AutoAwesome),
    BottomTab("tracks", "Треки", Icons.Default.MusicNote),
    BottomTab("collection", "Коллекция", Icons.Default.LibraryMusic),
    BottomTab("favorites", "Нравится", Icons.Default.Favorite)
)

private val PRIMARY_ROUTES = setOf("home", "tracks", "collection", "favorites")

@Composable
private fun OxSongRoot(app: OxSongApp) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val repo = app.repository
    val player = app.playbackController

    val settings by repo.settingsFlow.collectAsState(initial = app.settingsStore.settings.value)
    val allTracks by repo.tracksFlow.collectAsState(initial = emptyList())
    val playlists by repo.playlistsFlow.collectAsState(initial = emptyList())
    val playlistRefs by repo.playlistRefsFlow.collectAsState(initial = emptyList())
    val deckMeta by repo.deckMetaFlow.collectAsState(initial = null)
    val deckEntries by repo.deckEntriesFlow.collectAsState(initial = emptyList())
    val events by repo.recentEventsFlow.collectAsState(initial = emptyList())
    val artistCacheList by repo.artistCacheFlow.collectAsState(initial = emptyList())
    val cacheState by app.cacheCompiler.state.collectAsState()
    val p2pState by app.p2pTransferManager.state.collectAsState()
    val p2pPeers by app.p2pTransferManager.discovery.peers.collectAsState()
    val wifiDirectState by app.p2pTransferManager.wifiDirect.state.collectAsState()
    val syncState by app.syncPlayController.state.collectAsState()
    val pb by player.state.collectAsState()

    val filteredLib = remember(allTracks, settings.excludedFolderPaths, settings.folderAsAlbumPaths) {
        MusicRepository.filterLibrary(allTracks, settings)
    }
    val tracks = filteredLib.generalTracks
    val visibleTracks = filteredLib.visibleTracks
    val folderAlbums = filteredLib.folderAlbums

    LaunchedEffect(visibleTracks.size, artistCacheList.size) {
        app.cacheCompiler.refreshHealth(visibleTracks, artistCacheList.size)
    }

    val artistPhotos = remember(artistCacheList) {
        buildMap<String, String?> {
            for (item in artistCacheList) {
                put(ArtistParser.normalizeKey(item.artistName), item.imageUrl)
                put(item.artistName, item.imageUrl)
            }
        }
    }

    val basePalette = remember(settings.themeId) { paletteFor(settings.themeId) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED)
    }

    fun triggerScan() {
        scope.launch {
            val count = repo.scanLibrary()
            Toast.makeText(context, "Найдено треков: $count", Toast.LENGTH_SHORT).show()
            launch(Dispatchers.IO) {
                while (repo.probePendingBatch(80) > 0) {
                    delay(1200L)
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val granted = res[audioPermission] == true
        hasPermission = granted
        if (granted) triggerScan()
    }

    fun requestPermissions() {
        val perms = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
        permLauncher.launch(perms)
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && allTracks.isEmpty()) triggerScan()
    }

    var mixes by remember { mutableStateOf<List<SmartMix>>(emptyList()) }
    var audioDna by remember {
        mutableStateOf(AudioDnaReport(0, 0L, 0, 0, 0, emptyList(), 0L, 0, 0, emptyList(), emptyList(), emptyList()))
    }
    var yearReview by remember {
        mutableStateOf<YearReviewReport?>(null)
    }
    val chronicSkipIds = remember(tracks, events, settings.earlySkipThresholdSec) {
        SmartMixEngine.computeChronicSkipIds(
            tracks = tracks,
            events = events,
            earlyThresholdMs = settings.earlySkipThresholdSec * 1000L
        )
    }
    SideEffect {
        player.chronicSkipIdsProvider = { chronicSkipIds }
    }
    LaunchedEffect(tracks, events) {
        if (tracks.isEmpty()) {
            mixes = emptyList()
            yearReview = null
            return@LaunchedEffect
        }
        delay(120L)
        val (computedMixes, computedDna, computedReview) = withContext(Dispatchers.Default) {
            Triple(
                repo.buildSmartMixes(tracks, events),
                repo.computeAudioDna(tracks, events),
                repo.computeYearReview(tracks, events, 2026)
            )
        }
        mixes = computedMixes
        audioDna = computedDna
        yearReview = computedReview
    }

    var coverBackdropColor by remember { mutableStateOf<Color?>(null) }
    var coverAccentColor by remember { mutableStateOf<Color?>(null) }
    val currentArtUri = pb.currentTrack?.albumArtUri
    LaunchedEffect(currentArtUri, settings.useDynamicCoverAccent) {
        if (currentArtUri.isNullOrBlank()) {
            coverBackdropColor = null
            coverAccentColor = null
            return@LaunchedEffect
        }
        delay(280L)
        withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(currentArtUri)
                    .allowHardware(false)
                    .size(96)
                    .build()
                val res = app.sharedImageLoader.execute(req)
                if (res is SuccessResult) {
                    val bmp = (res.drawable as? BitmapDrawable)?.bitmap
                    if (bmp != null) {
                        val palette = Palette.from(bmp).maximumColorCount(12).generate()
                        coverBackdropColor = palette.darkMutedSwatch?.rgb?.let { Color(it) }
                        coverAccentColor = if (settings.useDynamicCoverAccent) {
                            (palette.lightVibrantSwatch?.rgb ?: palette.lightMutedSwatch?.rgb)?.let { Color(it) }
                        } else null
                    }
                }
            }
        }
    }

    val currentArtist = pb.currentTrack?.artist
    LaunchedEffect(currentArtist) {
        if (!currentArtist.isNullOrBlank()) {
            val primary = ArtistParser.primaryArtist(currentArtist)
            val key = ArtistParser.normalizeKey(primary)
            if (!artistPhotos.containsKey(key)) {
                withContext(Dispatchers.IO) { repo.fetchAndCacheArtistPhoto(primary) }
            }
        }
    }

    SideEffect {
        val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = basePalette.isLight
        controller.isAppearanceLightNavigationBars = basePalette.isLight
    }

    val showSnow = when (settings.snowfallMode) {
        SnowfallMode.AUTO -> basePalette.isNewYear
        SnowfallMode.ON -> true
        SnowfallMode.OFF -> false
    }

    val folderCount = remember(allTracks) { allTracks.map { it.folderPath }.distinct().size }

    val density = LocalDensity.current
    val config = LocalConfiguration.current

    var activeRoute by remember { mutableStateOf("home") }
    val navHistory = remember { mutableStateListOf<String>() }
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var lyricsEditorOpen by remember { mutableStateOf(false) }
    var lyricsEditorInitial by remember { mutableStateOf("") }
    var showAbout by remember { mutableStateOf(false) }
    var inspectorTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var inspectorTags by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var playlistPickerTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var showImportLrcDialog by remember { mutableStateOf(false) }
    var lrcDraft by remember { mutableStateOf("") }
    var showBackupDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var prefetchStatus by remember { mutableStateOf<String?>(null) }
    var prefetchRunning by remember { mutableStateOf(false) }
    var showImportPickerDialog by remember { mutableStateOf(false) }
    var importReportDialog by remember { mutableStateOf<PlaylistImportReport?>(null) }
    var importFromAutoScan by remember { mutableStateOf(false) }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var selectedArtistKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playlists.size, playlistRefs.size, settings.syncedFavoritesPlaylistVersion) {
        if (settings.syncedFavoritesPlaylistVersion < 2 && playlists.isNotEmpty() && playlistRefs.isNotEmpty()) {
            val added = withContext(Dispatchers.IO) { repo.syncFavoritesNamedPlaylistsToLikes() }
            if (added > 0) {
                app.settingsStore.update {
                    it.copy(
                        syncedFavoritesPlaylistToLikes = true,
                        syncedFavoritesPlaylistVersion = 2
                    )
                }
                Toast.makeText(context, "Плейлист Favorites добавлен в «Мне нравится»: $added тр.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val visitedPrimaryTabs = remember { mutableStateListOf("home") }

    val playlistFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val report = OtoPlaylistImporter.importFromUris(context, uris, repo, allTracks)
                withContext(Dispatchers.Main) {
                    importFromAutoScan = false
                    importReportDialog = report
                }
            }
        }
    }

    fun runAutoPlaylistImport() {
        scope.launch(Dispatchers.IO) {
            val report = OtoPlaylistImporter.importFromDeviceAuto(context, repo, allTracks)
            withContext(Dispatchers.Main) {
                importFromAutoScan = true
                importReportDialog = report
            }
        }
    }

    fun launchPlaylistFilePicker() {
        playlistFileLauncher.launch(
            arrayOf(
                "audio/x-mpegurl",
                "application/vnd.apple.mpegurl",
                "audio/mpegurl",
                "application/zip",
                "application/json",
                "text/plain",
                "*/*"
            )
        )
    }

    var miniPlayerCoverRect by remember { mutableStateOf<Rect?>(null) }
    var homeCoverRect by remember { mutableStateOf<Rect?>(null) }
    var nowPlayingCoverRect by remember { mutableStateOf<Rect?>(null) }
    val playerProgress = remember { Animatable(0f) }
    var playerAnimJob by remember { mutableStateOf<Job?>(null) }

    val fallbackNowPlayingRect = remember(config.screenWidthDp, density) {
        with(density) {
            val sidePx = 24.dp.toPx()
            val widthPx = (config.screenWidthDp.dp.toPx() - sidePx * 2f).coerceAtLeast(100f)
            val topPx = 104.dp.toPx()
            Rect(sidePx, topPx, sidePx + widthPx, topPx + widthPx)
        }
    }

    // Single authoritative coroutine driving open/close/drag settle — ZERO race!
    fun animatePlayerOpen(open: Boolean) {
        nowPlayingOpen = open
        playerAnimJob?.cancel()
        val target = if (open) 1f else 0f
        playerAnimJob = scope.launch {
            if (settings.playerOpenStyle == PlayerOpenStyle.INSTANT_SNAP) {
                playerProgress.snapTo(target)
            } else {
                playerProgress.animateTo(
                    targetValue = target,
                    animationSpec = MotionPresets.playerProgressSpec(
                        style = settings.playerOpenStyle,
                        opening = open,
                        speedScale = settings.animSpeedScale
                    )
                )
            }
        }
    }

    fun openNowPlayingWithFlight() = animatePlayerOpen(true)
    fun closeNowPlayingWithFlight() = animatePlayerOpen(false)

    fun openLyricsEditorForCurrent() {
        val track = pb.currentTrack ?: return
        lyricsEditorInitial = track.embeddedLyrics.orEmpty()
        lyricsEditorOpen = true
        scope.launch(Dispatchers.IO) {
            val fresh = repo.db.trackDao().getById(track.id) ?: track
            if (!fresh.embeddedLyrics.isNullOrBlank()) {
                withContext(Dispatchers.Main) {
                    lyricsEditorInitial = fresh.embeddedLyrics
                }
            }
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    fun navigateTo(route: String, resetHistory: Boolean = false) {
        if (route in PRIMARY_ROUTES && route !in visitedPrimaryTabs) {
            visitedPrimaryTabs.add(route)
        }
        if (route == activeRoute) return
        if (resetHistory) navHistory.clear()
        else if (navHistory.lastOrNull() != activeRoute) navHistory.add(activeRoute)
        activeRoute = route
    }

    BackHandler(enabled = drawerState.isOpen || lyricsEditorOpen || nowPlayingOpen || navHistory.isNotEmpty() || activeRoute != "home") {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            lyricsEditorOpen -> lyricsEditorOpen = false
            nowPlayingOpen -> closeNowPlayingWithFlight()
            navHistory.isNotEmpty() -> activeRoute = navHistory.removeAt(navHistory.lastIndex)
            activeRoute != "home" -> activeRoute = "home"
        }
    }

    fun openInspector(track: TrackEntity) {
        inspectorTrack = track
        inspectorTags = emptyMap()
        scope.launch(Dispatchers.IO) {
            if (!track.detailsProbed) repo.probeTrack(track)
            val fresh = repo.db.trackDao().getById(track.id) ?: track
            val tags = repo.readStreamTags(fresh)
            withContext(Dispatchers.Main) {
                inspectorTrack = fresh
                inspectorTags = tags
            }
        }
    }

    OxSongTheme(
        palette = basePalette,
        accentOverride = if (settings.useDynamicCoverAccent) coverAccentColor else null
    ) {
        val pal = LocalOxPalette.current
        val compilingPct = if (cacheState.isRunning) cacheState.progressPercent else null
        val isFlightMode = settings.playerOpenStyle == PlayerOpenStyle.SHARED_COVER_FLIGHT
        val activeFromRect = if (activeRoute == "home") homeCoverRect else miniPlayerCoverRect
        val hasValidFlightRects = activeFromRect != null && !activeFromRect.isEmpty && pb.currentTrack != null
        val hideCoverLambda = remember(isFlightMode, hasValidFlightRects) {
            {
                isFlightMode &&
                    hasValidFlightRects &&
                    playerProgress.value > 0.001f &&
                    playerProgress.value < 0.999f
            }
        }

        Box(modifier = Modifier.fillMaxSize().background(pal.background)) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = drawerState.isOpen || activeRoute != "home",
                drawerContent = {
                    OxSongDrawerContent(
                        currentTrack = pb.currentTrack,
                        trackCount = tracks.size,
                        folderCount = folderCount,
                        queueCount = pb.queue.size,
                        activeDeviceBadge = pb.activeDeviceBadge,
                        activeRoute = activeRoute,
                        cacheCompilingPercent = compilingPct,
                        p2pLive = p2pState.isHosting || syncState.role != SyncPlayRole.IDLE,
                        onNavigate = { route ->
                            scope.launch { drawerState.close() }
                            navigateTo(route)
                        },
                        onRescan = {
                            scope.launch { drawerState.close() }
                            if (hasPermission) triggerScan() else requestPermissions()
                        },
                        onShowAbout = {
                            scope.launch { drawerState.close() }
                            showAbout = true
                        }
                    )
                }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            MotionPresets.applyBackdropTransform(this, settings.playerOpenStyle, playerProgress.value)
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                        // Layer 1: Warm primary tabs isolated in their own composable (0 root recompositions on switch!)
                        val garlandActive = pal.isNewYear && settings.uiMode != UiMode.MINIMAL
                        PRIMARY_ROUTES.forEach { tabRoute ->
                            if (tabRoute in visitedPrimaryTabs) {
                                WarmTabContainer(
                                    isSelected = activeRoute == tabRoute,
                                    topPadding = if (garlandActive && tabRoute != "home") 22.dp else 0.dp
                                ) {
                                    when (tabRoute) {
                                        "home" -> HomeScreen(
                                            tracks = tracks,
                                            mixes = mixes,
                                            deckMeta = deckMeta,
                                            activeShuffleMode = settings.shuffleMode,
                                            uiMode = settings.uiMode,
                                            homeSwipeStyle = settings.homeSwipeStyle,
                                            controlsAnimStyle = settings.controlsAnimStyle,
                                            animSpeedScale = settings.animSpeedScale,
                                            isObscured = nowPlayingOpen,
                                            hideCoverProvider = hideCoverLambda,
                                            showCompilePromptBanner = settings.promptCacheCompileOnLaunch,
                                            uncompiledCount = cacheState.health.uncompiledCoverTracks,
                                            cacheCompilingPercent = compilingPct,
                                            playback = pb,
                                            positionMsFlow = player.positionMs,
                                            showSnow = showSnow && !nowPlayingOpen && activeRoute == "home",
                                            hasAudioPermission = hasPermission,
                                            onRequestPermission = { requestPermissions() },
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onOpenSearch = { navigateTo("tracks") },
                                            onOpenThemes = { navigateTo("themes") },
                                            onOpenCacheCompiler = { navigateTo("cache_compiler") },
                                            onOpenShuffleLab = { navigateTo("shuffle_lab") },
                                            onExpandNowPlaying = { openNowPlayingWithFlight() },
                                            onQuickShuffle = {
                                                if (tracks.isNotEmpty()) {
                                                    player.startShuffleDeck(
                                                        tracks = tracks,
                                                        mode = settings.shuffleMode,
                                                        source = PlaybackSource(PlaybackSourceKind.WAVE, "Волна 0x", moodKey = "ALL")
                                                    )
                                                }
                                            },
                                            onStartMoodWave = { mood -> if (tracks.isNotEmpty()) player.startMoodWave(tracks, mood) },
                                            onTogglePlay = { player.togglePlayPause() },
                                            onPrev = { player.previous() },
                                            onNext = { player.next() },
                                            onJumpToQueueIndex = { player.jumpToQueueIndex(it) },
                                            onToggleCurrentFavorite = { player.toggleCurrentFavorite() },
                                            onPlayMix = { mix ->
                                                val byId = tracks.associateBy { it.id }
                                                val mixTracks = mix.trackIds.mapNotNull { byId[it] }
                                                if (mixTracks.isNotEmpty()) {
                                                    player.startShuffleDeck(
                                                        tracks = mixTracks,
                                                        mode = settings.shuffleMode,
                                                        persistAsLibraryDeck = false,
                                                        source = PlaybackSource(PlaybackSourceKind.MIX, mix.title)
                                                    )
                                                    openNowPlayingWithFlight()
                                                }
                                            },
                                            onSelectShuffleModeAndPlay = { mode ->
                                                if (tracks.isNotEmpty()) {
                                                    player.startShuffleDeck(
                                                        tracks = tracks,
                                                        mode = mode,
                                                        source = PlaybackSource(PlaybackSourceKind.WAVE, "Волна 0x", moodKey = "ALL")
                                                    )
                                                    openNowPlayingWithFlight()
                                                }
                                            },
                                            onResetToGeneralWave = {
                                                if (tracks.isNotEmpty()) {
                                                    player.startShuffleDeck(
                                                        tracks = tracks,
                                                        mode = settings.shuffleMode,
                                                        persistAsLibraryDeck = true,
                                                        source = PlaybackSource(PlaybackSourceKind.WAVE, "Волна 0x", moodKey = "ALL")
                                                    )
                                                }
                                            },
                                            onCoverBoundsChanged = { homeCoverRect = it }
                                        )

                                        "tracks" -> TracksScreen(
                                            tracks = tracks,
                                            currentTrackId = pb.currentTrack?.id,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onPlayTrack = { list, track ->
                                                player.playTrackFromList(
                                                    tracks = list,
                                                    track = track,
                                                    reason = "Треки",
                                                    source = PlaybackSource(PlaybackSourceKind.LIBRARY, "Треки")
                                                )
                                            },
                                            onShuffleTracks = { list ->
                                                player.startShuffleDeck(
                                                    tracks = list,
                                                    mode = settings.shuffleMode,
                                                    persistAsLibraryDeck = false,
                                                    source = PlaybackSource(PlaybackSourceKind.LIBRARY, "Треки")
                                                )
                                            },
                                            onPlayNext = { player.playNextInQueue(it) },
                                            onAddToQueue = { player.addToQueue(it) },
                                            onToggleFavorite = { t -> scope.launch(Dispatchers.IO) { repo.setFavorite(t.id, !t.isFavorite) } },
                                            onToggleShuffleExclude = { t -> scope.launch(Dispatchers.IO) { repo.setExcludedFromShuffle(t.id, !t.isExcludedFromShuffle) } },
                                            onAddToPlaylist = { playlistPickerTrack = it },
                                            onShareOverWifi = { t ->
                                                app.p2pTransferManager.stageTracksForSharing(listOf(t), null)
                                                navigateTo("p2p_sync")
                                            },
                                            onShowInspector = { openInspector(it) }
                                        )

                                        "collection" -> CollectionHubScreen(
                                            tracks = tracks,
                                            playlistTracksPool = allTracks,
                                            folderAlbums = folderAlbums,
                                            artistPhotos = artistPhotos,
                                            playlists = playlists,
                                            crossRefs = playlistRefs,
                                            audioDna = audioDna,
                                            yearReview = yearReview,
                                            onRequestArtistPhoto = { artistName ->
                                                scope.launch(Dispatchers.IO) { repo.fetchAndCacheArtistPhoto(artistName) }
                                            },
                                            onPlayTracks = { list, source ->
                                                list.firstOrNull()?.let {
                                                    player.playTrackFromList(
                                                        tracks = list,
                                                        track = it,
                                                        reason = source.title,
                                                        source = source
                                                    )
                                                }
                                            },
                                            onOpenPlaylist = { id ->
                                                selectedPlaylistId = id
                                                navigateTo("playlist_detail")
                                            },
                                            onOpenArtist = { key ->
                                                selectedArtistKey = key
                                                navigateTo("artist_detail")
                                            },
                                            onCreatePlaylist = { name -> scope.launch(Dispatchers.IO) { repo.createPlaylist(name) } },
                                            onOpenImportDialog = { showImportPickerDialog = true },
                                            onImportAutoPlaylists = { runAutoPlaylistImport() },
                                            onOpenFolderSources = { navigateTo("folders") },
                                            onOpenYearReview = { navigateTo("year_review") },
                                            onForgiveSkips = { t ->
                                                scope.launch(Dispatchers.IO) { repo.forgiveTrackSkips(t.id) }
                                                Toast.makeText(context, "Скипы «${t.title}» прощены", Toast.LENGTH_SHORT).show()
                                            },
                                            onExcludeFromShuffle = { t ->
                                                scope.launch(Dispatchers.IO) { repo.setExcludedFromShuffle(t.id, true) }
                                                Toast.makeText(context, "«${t.title}» скрыт из перемешивания", Toast.LENGTH_SHORT).show()
                                            }
                                        )

                                        "favorites" -> FavoritesScreen(
                                            tracks = allTracks,
                                            currentTrackId = pb.currentTrack?.id,
                                            onPlayTrack = { list, track ->
                                                player.playTrackFromList(
                                                    tracks = list,
                                                    track = track,
                                                    reason = "Мне нравится",
                                                    source = PlaybackSource(PlaybackSourceKind.FAVORITES, "Мне нравится")
                                                )
                                            },
                                            onShuffleTracks = { list ->
                                                player.startShuffleDeck(
                                                    tracks = list,
                                                    mode = settings.shuffleMode,
                                                    persistAsLibraryDeck = false,
                                                    source = PlaybackSource(PlaybackSourceKind.FAVORITES, "Мне нравится")
                                                )
                                            },
                                            onPlayNext = { player.playNextInQueue(it) },
                                            onAddToQueue = { player.addToQueue(it) },
                                            onToggleFavorite = { t -> scope.launch(Dispatchers.IO) { repo.setFavorite(t.id, !t.isFavorite) } },
                                            onToggleShuffleExclude = { t -> scope.launch(Dispatchers.IO) { repo.setExcludedFromShuffle(t.id, !t.isExcludedFromShuffle) } },
                                            onAddToPlaylist = { playlistPickerTrack = it },
                                            onShowInspector = { openInspector(it) }
                                        )
                                    }
                                }
                            }
                        }

                        // Lush double-draped spruce & fairy-bulb New Year garland across all primary tabs
                        if (pal.isNewYear && settings.uiMode != UiMode.MINIMAL && activeRoute in PRIMARY_ROUTES) {
                            NewYearGarland(
                                wireColor = pal.textMuted,
                                bulbPrimary = pal.accent,
                                bulbSecondary = pal.secondary,
                                active = !nowPlayingOpen && !lyricsEditorOpen,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .zIndex(1.5f)
                            )
                        }

                        // Layer 2: Secondary routes rendered above warm primary tabs
                        AnimatedVisibility(
                            visible = activeRoute !in PRIMARY_ROUTES,
                            enter = fadeIn(tween(170)),
                            exit = fadeOut(tween(140)),
                            modifier = Modifier.fillMaxSize().zIndex(2f)
                        ) {
                            Crossfade(
                                targetState = if (activeRoute !in PRIMARY_ROUTES) activeRoute else "",
                                animationSpec = tween(160),
                                modifier = Modifier.fillMaxSize().background(pal.background),
                                label = "secondaryCrossfade"
                            ) { route ->
                                when (route) {
                                    "artist_detail" -> {
                                    val artistGroup = remember(allTracks, selectedArtistKey) {
                                        val key = selectedArtistKey ?: return@remember null
                                        ArtistParser.groupTracksByArtist(allTracks).firstOrNull { it.key == key }
                                    }
                                    if (artistGroup == null) {
                                        LaunchedEffect(Unit) {
                                            activeRoute = navHistory.removeLastOrNull() ?: "collection"
                                        }
                                    } else {
                                        val photo = artistPhotos[artistGroup.key] ?: artistPhotos[artistGroup.displayName]
                                        ArtistDetailScreen(
                                            group = artistGroup,
                                            artistPhotoUrl = photo,
                                            currentTrackId = pb.currentTrack?.id,
                                            onRequestArtistPhoto = { name ->
                                                scope.launch(Dispatchers.IO) { repo.fetchAndCacheArtistPhoto(name) }
                                            },
                                            onBack = { activeRoute = navHistory.removeLastOrNull() ?: "collection" },
                                            onPlayTrack = { list, track ->
                                                player.playTrackFromList(
                                                    tracks = list,
                                                    track = track,
                                                    reason = artistGroup.displayName,
                                                    source = PlaybackSource(PlaybackSourceKind.ARTIST, artistGroup.displayName)
                                                )
                                            },
                                            onShuffleTracks = { list ->
                                                player.startShuffleDeck(
                                                    tracks = list,
                                                    mode = settings.shuffleMode,
                                                    persistAsLibraryDeck = false,
                                                    source = PlaybackSource(PlaybackSourceKind.ARTIST, artistGroup.displayName)
                                                )
                                            },
                                            onAddAllToFavorites = {
                                                scope.launch(Dispatchers.IO) {
                                                    val ids = artistGroup.tracks.map { it.id }
                                                    repo.setTracksFavorite(ids, true)
                                                    withContext(Dispatchers.Main) {
                                                        Toast.makeText(context, "Добавлено в «Нравится»: ${ids.size} тр.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            onShareAllOverWifi = {
                                                if (artistGroup.tracks.isNotEmpty()) {
                                                    app.p2pTransferManager.stageTracksForSharing(artistGroup.tracks, artistGroup.displayName)
                                                    navigateTo("p2p_sync")
                                                }
                                            },
                                            onPlayNext = { player.playNextInQueue(it) },
                                            onAddToQueue = { player.addToQueue(it) },
                                            onToggleFavorite = { t -> scope.launch(Dispatchers.IO) { repo.setFavorite(t.id, !t.isFavorite) } },
                                            onToggleShuffleExclude = { t -> scope.launch(Dispatchers.IO) { repo.setExcludedFromShuffle(t.id, !t.isExcludedFromShuffle) } },
                                            onAddToPlaylist = { playlistPickerTrack = it },
                                            onShareOverWifi = { t ->
                                                app.p2pTransferManager.stageTracksForSharing(listOf(t), null)
                                                navigateTo("p2p_sync")
                                            },
                                            onShowInspector = { openInspector(it) }
                                        )
                                    }
                                }

                                "playlist_detail" -> {
                                    val playlist = playlists.firstOrNull { it.id == selectedPlaylistId }
                                    if (playlist == null) {
                                        LaunchedEffect(Unit) {
                                            activeRoute = navHistory.removeLastOrNull() ?: "collection"
                                        }
                                    } else {
                                        val allTrackMap = remember(allTracks) { allTracks.associateBy { it.id } }
                                        val plTracks = remember(playlistRefs, allTrackMap, playlist.id) {
                                            playlistRefs
                                                .filter { it.playlistId == playlist.id }
                                                .sortedBy { it.position }
                                                .mapNotNull { allTrackMap[it.trackId] }
                                        }
                                        PlaylistDetailScreen(
                                            playlist = playlist,
                                            playlistTracks = plTracks,
                                            libraryTracks = visibleTracks,
                                            currentTrackId = pb.currentTrack?.id,
                                            onBack = { activeRoute = navHistory.removeLastOrNull() ?: "collection" },
                                            onPlayTrack = { list, track ->
                                                player.playTrackFromList(
                                                    tracks = list,
                                                    track = track,
                                                    reason = playlist.name,
                                                    source = PlaybackSource(PlaybackSourceKind.PLAYLIST, playlist.name)
                                                )
                                            },
                                            onShuffleTracks = { list ->
                                                player.startShuffleDeck(
                                                    tracks = list,
                                                    mode = settings.shuffleMode,
                                                    persistAsLibraryDeck = false,
                                                    source = PlaybackSource(PlaybackSourceKind.PLAYLIST, playlist.name)
                                                )
                                            },
                                            onAddAllToFavorites = {
                                                scope.launch(Dispatchers.IO) {
                                                    val count = repo.addPlaylistToFavorites(playlist.id)
                                                    withContext(Dispatchers.Main) {
                                                        Toast.makeText(context, "Добавлено в «Нравится»: $count тр.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            onSharePlaylistOverWifi = {
                                                if (plTracks.isNotEmpty()) {
                                                    app.p2pTransferManager.stageTracksForSharing(plTracks, playlist.name)
                                                    navigateTo("p2p_sync")
                                                }
                                            },
                                            onRenamePlaylist = { newName ->
                                                scope.launch(Dispatchers.IO) { repo.renamePlaylist(playlist.id, newName) }
                                            },
                                            onDeletePlaylist = {
                                                scope.launch(Dispatchers.IO) { repo.deletePlaylist(playlist.id) }
                                                activeRoute = navHistory.removeLastOrNull() ?: "collection"
                                            },
                                            onAddTracksToPlaylist = { ids ->
                                                scope.launch(Dispatchers.IO) { repo.addTracksToPlaylist(playlist.id, ids) }
                                            },
                                            onRemoveTrackFromPlaylist = { track ->
                                                scope.launch(Dispatchers.IO) { repo.removeTrackFromPlaylist(playlist.id, track.id) }
                                            },
                                            onPlayNext = { player.playNextInQueue(it) },
                                            onAddToQueue = { player.addToQueue(it) },
                                            onToggleFavorite = { t -> scope.launch(Dispatchers.IO) { repo.setFavorite(t.id, !t.isFavorite) } },
                                            onToggleShuffleExclude = { t -> scope.launch(Dispatchers.IO) { repo.setExcludedFromShuffle(t.id, !t.isExcludedFromShuffle) } },
                                            onAddToPlaylist = { playlistPickerTrack = it },
                                            onShowInspector = { openInspector(it) }
                                        )
                                    }
                                }

                                "folders" -> FolderSourcesScreen(
                                    allTracks = allTracks,
                                    excludedPaths = settings.excludedFolderPaths,
                                    folderAsAlbumPaths = settings.folderAsAlbumPaths,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onToggleFolderIncluded = { path ->
                                        app.settingsStore.update { st ->
                                            val next = if (path in st.excludedFolderPaths) st.excludedFolderPaths - path else st.excludedFolderPaths + path
                                            st.copy(excludedFolderPaths = next)
                                        }
                                    },
                                    onToggleFolderAsAlbum = { path ->
                                        app.settingsStore.update { st ->
                                            val next = if (path in st.folderAsAlbumPaths) st.folderAsAlbumPaths - path else st.folderAsAlbumPaths + path
                                            st.copy(folderAsAlbumPaths = next)
                                        }
                                    },
                                    onQuickHideClutter = { clutter ->
                                        app.settingsStore.update { st ->
                                            st.copy(excludedFolderPaths = st.excludedFolderPaths + clutter)
                                        }
                                        Toast.makeText(context, "Скрыто папок: ${clutter.size}", Toast.LENGTH_SHORT).show()
                                    }
                                )

                                "queue" -> QueueScreen(
                                    queue = pb.queue,
                                    currentIndex = pb.currentIndex,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onJump = { player.jumpToQueueIndex(it) },
                                    onRemove = { player.removeFromQueue(it) }
                                )

                                "p2p_sync" -> P2pSyncScreen(
                                    p2pState = p2pState,
                                    discoveredPeers = p2pPeers,
                                    wifiDirectState = wifiDirectState,
                                    syncState = syncState,
                                    playlists = playlists,
                                    crossRefs = playlistRefs,
                                    allTracks = allTracks,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onStartDiscovery = { app.p2pTransferManager.discovery.startDiscovery() },
                                    onStopDiscovery = { app.p2pTransferManager.discovery.stopDiscovery() },
                                    onWifiDirectDiscover = { app.p2pTransferManager.wifiDirect.startDiscovery() },
                                    onWifiDirectCreateGroup = { app.p2pTransferManager.wifiDirect.createGroup() },
                                    onWifiDirectConnect = { addr -> app.p2pTransferManager.wifiDirect.connect(addr) },
                                    onStageTracks = { list, name -> app.p2pTransferManager.stageTracksForSharing(list, name) },
                                    onStopSharing = { app.p2pTransferManager.stopSharing() },
                                    onReceiveFromPeer = { ip, port ->
                                        app.p2pTransferManager.receiveFromPeer(ip, port) { summary ->
                                            Toast.makeText(context, summary, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onStartSyncHost = { app.syncPlayController.startHost() },
                                    onJoinSyncHost = { ip, port -> app.syncPlayController.joinHost(ip, port) },
                                    onStopSync = { app.syncPlayController.stopSession() },
                                    onAudioOffsetChanged = { app.syncPlayController.setAudioOffsetMs(it) },
                                    onAutoSaveChanged = { app.syncPlayController.setAutoSaveStreamedTracks(it) },
                                    onSaveCurrentRemoteTrack = { app.syncPlayController.saveCurrentRemoteTrack() }
                                )

                                "shuffle_lab" -> ShuffleLabScreen(
                                    tracks = tracks,
                                    activeMode = settings.shuffleMode,
                                    deckMeta = deckMeta,
                                    deckEntries = deckEntries,
                                    demoteChronicSkipsInWave = settings.demoteChronicSkipsInWave,
                                    chronicSkipCount = chronicSkipIds.size,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onSelectMode = { mode ->
                                        app.settingsStore.update { it.copy(shuffleMode = mode) }
                                        scope.launch(Dispatchers.IO) {
                                            repo.dealNewDeck(
                                                mode = mode,
                                                tracksOverride = tracks,
                                                chronicSkipTrackIds = chronicSkipIds
                                            )
                                        }
                                    },
                                    onToggleDemoteChronicSkips = { enabled ->
                                        app.settingsStore.update { it.copy(demoteChronicSkipsInWave = enabled) }
                                        scope.launch(Dispatchers.IO) {
                                            repo.dealNewDeck(
                                                mode = settings.shuffleMode,
                                                tracksOverride = tracks,
                                                chronicSkipTrackIds = if (enabled) chronicSkipIds else emptySet()
                                            )
                                        }
                                    },
                                    onReshufflePlay = { if (tracks.isNotEmpty()) player.startShuffleDeck(tracks, settings.shuffleMode) },
                                    onRestoreExcluded = { t -> scope.launch(Dispatchers.IO) { repo.setExcludedFromShuffle(t.id, false) } }
                                )

                                "equalizer" -> EqualizerScreen(
                                    state = pb,
                                    replayGainMode = settings.replayGainMode,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onToggleEq = { player.updateEq(enabled = it) },
                                    onChangePreamp = { player.updateEq(preampDb = it, presetName = "Custom") },
                                    onChangeBand = { idx, gain ->
                                        val updated = pb.eqBands.toMutableList()
                                        if (idx in updated.indices) updated[idx] = gain
                                        player.updateEq(bands = updated, presetName = "Custom")
                                    },
                                    onApplyPreset = { name, preamp, bands -> player.updateEq(enabled = true, preampDb = preamp, bands = bands, presetName = name) },
                                    onSelectDeviceProfile = { key, label -> player.loadEqProfileForDevice(key, label) },
                                    onChangeReplayGain = { mode -> app.settingsStore.update { it.copy(replayGainMode = mode) } }
                                )

                                "stats" -> StatsScreen(
                                    dna = audioDna,
                                    yearReview = yearReview,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onOpenYearReview = { navigateTo("year_review") },
                                    onForgiveSkips = { t ->
                                        scope.launch(Dispatchers.IO) { repo.forgiveTrackSkips(t.id) }
                                        Toast.makeText(context, "Скипы «${t.title}» прощены", Toast.LENGTH_SHORT).show()
                                    },
                                    onExcludeFromShuffle = { t ->
                                        scope.launch(Dispatchers.IO) { repo.setExcludedFromShuffle(t.id, true) }
                                        Toast.makeText(context, "«${t.title}» скрыт из перемешивания", Toast.LENGTH_SHORT).show()
                                    }
                                )

                                "year_review" -> {
                                    val report = yearReview ?: repo.computeYearReview(tracks, events, 2026)
                                    YearReviewScreen(
                                        report = report,
                                        onClose = { activeRoute = navHistory.removeLastOrNull() ?: "home" }
                                    )
                                }

                                "themes" -> ThemesScreen(
                                    settings = settings,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onSelectTheme = { id -> app.settingsStore.update { it.copy(themeId = id) } },
                                    onSelectUiMode = { mode -> app.settingsStore.update { it.copy(uiMode = mode) } },
                                    onUpdateSnowfall = { mode -> app.settingsStore.update { it.copy(snowfallMode = mode) } },
                                    onToggleDynamicCover = { enabled -> app.settingsStore.update { it.copy(useDynamicCoverAccent = enabled) } }
                                )

                                "animation_lab" -> AnimationLabScreen(
                                    settings = settings,
                                    sampleTracks = tracks.take(5),
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onUpdateSettings = { app.settingsStore.update(it) },
                                    onOpenNowPlayingPreview = {
                                        if (pb.currentTrack == null && tracks.isNotEmpty()) {
                                            player.startShuffleDeck(tracks, settings.shuffleMode)
                                        }
                                        openNowPlayingWithFlight()
                                    }
                                )

                                "cache_compiler" -> CacheCompilerScreen(
                                    compileState = cacheState,
                                    promptOnLaunch = settings.promptCacheCompileOnLaunch,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onStartCompile = { opts -> app.cacheCompiler.startCompilation(visibleTracks, opts) },
                                    onCancelCompile = { app.cacheCompiler.cancel() },
                                    onTogglePromptOnLaunch = { enabled -> app.settingsStore.update { it.copy(promptCacheCompileOnLaunch = enabled) } },
                                    onClearCoverCache = {
                                        app.cacheCompiler.clearCoverCache(visibleTracks, artistCacheList.size)
                                        Toast.makeText(context, "Кэш обложек очищен", Toast.LENGTH_SHORT).show()
                                    }
                                )

                                "settings" -> SettingsScreen(
                                    settings = settings,
                                    prefetchStatus = if (cacheState.isRunning) "${cacheState.progressPercent}% · ${cacheState.stageTitle}" else prefetchStatus,
                                    onBack = { activeRoute = navHistory.removeLastOrNull() ?: "home" },
                                    onUpdateSettings = { app.settingsStore.update(it) },
                                    onOpenThemes = { navigateTo("themes") },
                                    onOpenAnimationLab = { navigateTo("animation_lab") },
                                    onOpenCacheCompiler = { navigateTo("cache_compiler") },
                                    onOpenFolders = { navigateTo("folders") },
                                    onOpenImportPlaylists = { showImportPickerDialog = true },
                                    onOpenShuffleLab = { navigateTo("shuffle_lab") },
                                    onOpenEqualizer = { navigateTo("equalizer") },
                                    onStartPrefetch = {
                                        if (!prefetchRunning && visibleTracks.isNotEmpty()) {
                                            prefetchRunning = true
                                            prefetchStatus = "Подготовка кэша…"
                                            scope.launch(Dispatchers.IO) {
                                                repo.prefetchLibraryMetadata(visibleTracks) { done, total, label ->
                                                    prefetchStatus = "$done / $total · $label"
                                                }
                                                withContext(Dispatchers.Main) {
                                                    prefetchRunning = false
                                                    prefetchStatus = "Готово! Фото и тексты закэшированы."
                                                    Toast.makeText(context, "Офлайн-кэш обновлён", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    },
                                    onResetStats = {
                                        scope.launch(Dispatchers.IO) {
                                            repo.resetAllStats()
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Статистика и скипы сброшены", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onExportBackup = {
                                        scope.launch(Dispatchers.IO) {
                                            val json = repo.exportBackupJson()
                                            withContext(Dispatchers.Main) { showBackupDialog = "export" to json }
                                        }
                                    },
                                    onImportBackup = { showBackupDialog = "import" to "" },
                                    onShowAbout = { showAbout = true }
                                )
                                }
                            }
                        }
                    }

                    // Bottom MiniPlayer (smooth animated expand/collapse outside Home) + clean 4-tab bar
                    if (activeRoute !in setOf("year_review", "animation_lab", "cache_compiler")) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            AnimatedVisibility(
                                visible = activeRoute != "home" && pb.currentTrack != null,
                                enter = fadeIn(tween(180)) + expandVertically(tween(220, easing = MotionPresets.AppleExpoEasing), expandFrom = Alignment.Bottom),
                                exit = fadeOut(tween(140)) + shrinkVertically(tween(200, easing = MotionPresets.AppleExpoEasing), shrinkTowards = Alignment.Bottom)
                            ) {
                                MiniPlayer(
                                    state = pb,
                                    positionMsFlow = player.positionMs,
                                    onExpand = { openNowPlayingWithFlight() },
                                    onTogglePlay = { player.togglePlayPause() },
                                    onJumpToQueueIndex = { player.jumpToQueueIndex(it) },
                                    onCoverBoundsChanged = { miniPlayerCoverRect = it },
                                    hideCoverProvider = hideCoverLambda
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(pal.surface)
                            ) {
                                if (pal.isNewYear) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(
                                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                                    listOf(
                                                        Color.Transparent,
                                                        Color(0xFFCFE8FF).copy(alpha = 0.55f),
                                                        pal.accent.copy(alpha = 0.45f),
                                                        Color(0xFFCFE8FF).copy(alpha = 0.55f),
                                                        Color.Transparent
                                                    )
                                                )
                                            )
                                    )
                                } else {
                                    HorizontalDivider(color = pal.hairline)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    BOTTOM_TABS.forEach { tab ->
                                        BottomTabItem(
                                            tab = tab,
                                            selected = activeRoute == tab.route,
                                            onClick = { navigateTo(tab.route, resetHistory = tab.route == "home") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Cheap black scrim quad (0.1ms GPU instead of 9ms offscreen RenderTarget alpha!)
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(9f)
                    .drawBehind {
                        val a = MotionPresets.backdropScrimAlpha(settings.playerOpenStyle, playerProgress.value)
                        if (a > 0.001f) drawRect(Color.Black.copy(alpha = a))
                    }
            )

            // Persistent NowPlayingScreen — ZERO mount/unmount flicker, 1:1 draw-phase GPU gesture!
            if (pb.currentTrack != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f)
                        .graphicsLayer {
                            MotionPresets.applyPlayerSheetTransform(
                                scope = this,
                                style = settings.playerOpenStyle,
                                progress = playerProgress.value
                            )
                        }
                ) {
                    NowPlayingScreen(
                        state = pb,
                        uiMode = settings.uiMode,
                        positionMsFlow = player.positionMs,
                        waveformBarsFlow = player.waveformBars,
                        artistPhotoUrl = pb.currentTrack?.artist?.let {
                            val primary = ArtistParser.primaryArtist(it)
                            artistPhotos[ArtistParser.normalizeKey(primary)] ?: artistPhotos[it]
                        },
                        showWaveform = settings.showWaveformSeekbar,
                        showSnow = showSnow,
                        dominantBackdropColor = coverBackdropColor,
                        onCollapse = { closeNowPlayingWithFlight() },
                        onTogglePlay = { player.togglePlayPause() },
                        onPrev = { player.previous() },
                        onNext = { player.next() },
                        onJumpToQueueIndex = { player.jumpToQueueIndex(it) },
                        onSeek = { player.seekTo(it) },
                        onCycleRepeat = { player.cycleRepeatMode() },
                        onToggleShuffle = {
                            player.toggleShuffleInPlace()
                            val msg = if (player.state.value.shuffleEnabled) "Перемешивание включено" else "Обычный порядок"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        onOpenShuffleSettings = {
                            animatePlayerOpen(false)
                            navigateTo("shuffle_lab")
                        },
                        onStartArtistWave = {
                            val t = pb.currentTrack ?: return@NowPlayingScreen
                            player.startArtistWave(tracks, t)
                            Toast.makeText(context, "Волна по артисту «${t.artist}»", Toast.LENGTH_SHORT).show()
                        },
                        onCycleAbLoop = { player.cycleAbLoop() },
                        onSetSpeedPitch = { s, p -> player.setSpeedAndPitch(s, p) },
                        onToggleFavorite = { player.toggleCurrentFavorite() },
                        onSetSleepMinutes = { player.setSleepTimerMinutes(it) },
                        onSetSleepEndOfTrack = { player.setSleepTimerEndOfTrack() },
                        onOpenQueue = { animatePlayerOpen(false); navigateTo("queue") },
                        onOpenEqualizer = { animatePlayerOpen(false); navigateTo("equalizer") },
                        onOpenStreamInspector = { pb.currentTrack?.let { openInspector(it) } },
                        onImportLrc = { lrcDraft = ""; showImportLrcDialog = true },
                        onRefreshLyricsOnline = { player.refreshLyricsForCurrent(forceOnline = true) },
                        onOpenLyricsEditor = { openLyricsEditorForCurrent() },
                        onOpenAnimationLab = {
                            animatePlayerOpen(false)
                            navigateTo("animation_lab")
                        },
                        coverSwitchStyle = settings.coverSwitchStyle,
                        controlsAnimStyle = settings.controlsAnimStyle,
                        animSpeedScale = settings.animSpeedScale,
                        onCoverBoundsChanged = { nowPlayingCoverRect = it },
                        hideActiveCoverProvider = hideCoverLambda,
                        isExpanded = nowPlayingOpen,
                        onDragExpandDelta = { dy, h ->
                            playerAnimJob?.cancel()
                            val next = (playerProgress.value - dy / h).coerceIn(0f, 1f)
                            scope.launch { playerProgress.snapTo(next) }
                        },
                        onDragExpandEnd = { velY ->
                            if (playerProgress.value < 0.80f || velY > 900f) {
                                animatePlayerOpen(false)
                            } else {
                                animatePlayerOpen(true)
                            }
                        }
                    )
                }
            }

            // Shared-element-style Hero Cover Art Flight Overlay (pure draw-phase, live track!)
            if (isFlightMode && pb.currentTrack != null) {
                Box(modifier = Modifier.fillMaxSize().zIndex(12f)) {
                    HeroCoverFlightOverlay(
                        track = pb.currentTrack,
                        fromRect = if (activeRoute == "home") homeCoverRect else miniPlayerCoverRect,
                        toRect = nowPlayingCoverRect ?: fallbackNowPlayingRect,
                        fromCornerDp = if (activeRoute == "home") 22.dp else 10.dp,
                        toCornerDp = 22.dp,
                        progressProvider = { playerProgress.value }
                    )
                }
            }

            // Full-screen Interactive Lyrics Editor Overlay
            AnimatedVisibility(
                visible = lyricsEditorOpen && pb.currentTrack != null,
                enter = slideInVertically(tween(240)) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160))
            ) {
                val track = pb.currentTrack
                if (track != null) {
                    LyricsEditorScreen(
                        track = track,
                        initialRawLyrics = lyricsEditorInitial,
                        isPlaying = pb.isPlaying,
                        durationMs = pb.durationMs,
                        positionMsFlow = player.positionMs,
                        onBack = { lyricsEditorOpen = false },
                        onTogglePlay = { player.togglePlayPause() },
                        onSeek = { player.seekTo(it) },
                        onFetchDraftOnline = { onLoaded ->
                            scope.launch(Dispatchers.IO) {
                                val fetched = repo.onlineClient.fetchLyrics(
                                    artist = track.artist,
                                    title = track.title,
                                    album = track.album,
                                    durationSec = (track.durationMs / 1000L).toInt()
                                )
                                withContext(Dispatchers.Main) {
                                    onLoaded(fetched)
                                    Toast.makeText(
                                        context,
                                        if (!fetched.isNullOrBlank()) "Текст загружен из LRCLIB" else "Текст не найден",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onSave = { rawLrc ->
                            scope.launch(Dispatchers.IO) {
                                repo.saveCustomLyrics(track.id, rawLrc)
                                player.refreshLyricsForCurrent(forceOnline = false)
                                withContext(Dispatchers.Main) {
                                    lyricsEditorOpen = false
                                    Toast.makeText(context, "Текст и тайминги сохранены", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }
        }

        inspectorTrack?.let { track ->
            StreamInspectorSheet(track = track, tags = inspectorTags, onDismiss = { inspectorTrack = null })
        }

        playlistPickerTrack?.let { track ->
            AlertDialog(
                onDismissRequest = { playlistPickerTrack = null },
                containerColor = pal.surfaceElevated,
                titleContentColor = pal.textPrimary,
                textContentColor = pal.textSecondary,
                title = { Text("Добавить в плейлист") },
                text = {
                    Column {
                        if (playlists.isEmpty()) Text("Создайте плейлист во вкладке «Коллекция → Плейлисты».")
                        else playlists.forEach { pl ->
                            TextButton(
                                onClick = {
                                    scope.launch(Dispatchers.IO) { repo.addTrackToPlaylist(pl.id, track.id) }
                                    Toast.makeText(context, "Добавлено в «${pl.name}»", Toast.LENGTH_SHORT).show()
                                    playlistPickerTrack = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(pl.name, color = pal.accent) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { playlistPickerTrack = null }) { Text("Закрыть", color = pal.textSecondary) } }
            )
        }

        if (showImportLrcDialog) {
            AlertDialog(
                onDismissRequest = { showImportLrcDialog = false },
                containerColor = pal.surfaceElevated,
                titleContentColor = pal.textPrimary,
                title = { Text("Вставить текст (.lrc)") },
                text = { OutlinedTextField(value = lrcDraft, onValueChange = { lrcDraft = it }, placeholder = { Text("[00:12.50] Первая строка...") }, minLines = 5, maxLines = 10) },
                confirmButton = {
                    TextButton(onClick = {
                        val currentId = pb.currentTrack?.id
                        if (currentId != null && lrcDraft.isNotBlank()) {
                            scope.launch(Dispatchers.IO) { repo.saveCustomLyrics(currentId, lrcDraft); player.refreshLyricsForCurrent() }
                        }
                        showImportLrcDialog = false
                    }) { Text("Сохранить", color = pal.accent) }
                },
                dismissButton = { TextButton(onClick = { showImportLrcDialog = false }) { Text("Отмена", color = pal.textSecondary) } }
            )
        }

        showBackupDialog?.let { (mode, content) ->
            var text by remember(mode, content) { mutableStateOf(content) }
            AlertDialog(
                onDismissRequest = { showBackupDialog = null },
                containerColor = pal.surfaceElevated,
                titleContentColor = pal.textPrimary,
                title = { Text(if (mode == "export") "Резервная копия JSON" else "Восстановить из JSON") },
                text = { OutlinedTextField(value = text, onValueChange = { if (mode == "import") text = it }, readOnly = mode == "export", minLines = 6, maxLines = 10) },
                confirmButton = {
                    TextButton(onClick = {
                        if (mode == "import" && text.isNotBlank()) {
                            scope.launch(Dispatchers.IO) {
                                val ok = repo.importBackupJson(text)
                                withContext(Dispatchers.Main) { Toast.makeText(context, if (ok) "Восстановлено" else "Ошибка JSON", Toast.LENGTH_SHORT).show() }
                            }
                        }
                        showBackupDialog = null
                    }) { Text(if (mode == "export") "Готово" else "Восстановить", color = pal.accent) }
                },
                dismissButton = { TextButton(onClick = { showBackupDialog = null }) { Text("Закрыть", color = pal.textSecondary) } }
            )
        }

        if (showImportPickerDialog) {
            AlertDialog(
                onDismissRequest = { showImportPickerDialog = false },
                containerColor = pal.surfaceElevated,
                titleContentColor = pal.textPrimary,
                textContentColor = pal.textSecondary,
                title = { Text("Импорт плейлистов") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Выберите способ переноса плейлистов из Oto Music:")
                        TextButton(
                            onClick = { showImportPickerDialog = false; runAutoPlaylistImport() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Автопоиск на телефоне (MediaStore / .m3u)", color = pal.accent) }
                        TextButton(
                            onClick = { showImportPickerDialog = false; launchPlaylistFilePicker() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Выбрать файл (.m3u / .m3u8 / .pls / .zip)", color = pal.textPrimary) }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showImportPickerDialog = false }) { Text("Закрыть", color = pal.textSecondary) }
                }
            )
        }

        importReportDialog?.let { report ->
            AlertDialog(
                onDismissRequest = { importReportDialog = null },
                containerColor = pal.surfaceElevated,
                titleContentColor = pal.textPrimary,
                textContentColor = pal.textSecondary,
                title = { Text("Результат импорта") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Проверено источников: ${report.sourcesScanned}")
                        Text("Создано плейлистов: ${report.createdCount}")
                        Text("Обновлено существующих: ${report.updatedCount}")
                        Text("Найдено треков: ${report.matchedTracks}")
                        Text("Не найдено треков: ${report.unmatchedTracks}")
                        if (importFromAutoScan && report.createdCount == 0 && report.updatedCount == 0) {
                            Text(
                                "\nЕсли Oto Music хранит плейлисты внутри себя: откройте в Oto Music ⋮ у плейлиста → Экспорт, а затем выберите полученный файл .m3u / .m3u8 кнопкой «Из файла .m3u / .zip».",
                                color = pal.accent
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { importReportDialog = null }) { Text("Готово", color = pal.accent) }
                }
            )
        }

        if (showAbout) {
            AlertDialog(
                onDismissRequest = { showAbout = false },
                containerColor = pal.surfaceElevated,
                titleContentColor = pal.textPrimary,
                textContentColor = pal.textSecondary,
                title = { Text("0xSong v3.9") },
                text = {
                    Text(
                        "• Убраны offscreen RenderTarget-слои (честные 120 FPS на GPU)\n" +
                            "• Исправлена старая обложка при сворачивании на «Волну 0x»\n" +
                            "• Кэширование путей гирлянды (drawWithCache) без аллокаций\n" +
                            "• Тема «Новогодняя сказка» с 3D-шапкой снега и еловой гирляндой\n" +
                            "• Единая корутина переходов без гонки, импорт плейлистов из Oto Music"
                    )
                },
                confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Закрыть", color = pal.accent) } }
            )
        }
    }
}

@Composable
private fun WarmTabContainer(
    isSelected: Boolean,
    topPadding: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val tabAlphaState = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "tabAlpha"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (isSelected) 1f else 0f)
            .graphicsLayer {
                val a = tabAlphaState.value
                // Keep settled tabs at alpha = 1f (parked offscreen) so HWUI allocates ZERO RenderTargets!
                alpha = if (!isSelected && a < 0.01f) 1f else if (a >= 0.99f) 1f else a
                translationX = if (!isSelected && a < 0.01f) 100_000f else 0f
            }
            .padding(top = topPadding)
    ) {
        content()
    }
}

@Composable
private fun BottomTabItem(
    tab: BottomTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    val pal = LocalOxPalette.current
    val tint by animateColorAsState(if (selected) pal.accent else pal.textMuted, tween(150), label = "tabTint")
    val pillBg by animateColorAsState(if (selected) pal.accent.copy(alpha = 0.14f) else Color.Transparent, spring(stiffness = Spring.StiffnessMediumLow), label = "tabBg")
    TactileBox(
        onClick = onClick,
        pressedScale = 0.92f
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(pillBg).padding(horizontal = 16.dp, vertical = 4.dp)
            ) { Icon(tab.icon, contentDescription = tab.label, tint = tint) }
            Text(tab.label, fontSize = 10.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = if (selected) pal.textPrimary else pal.textMuted)
        }
    }
}
