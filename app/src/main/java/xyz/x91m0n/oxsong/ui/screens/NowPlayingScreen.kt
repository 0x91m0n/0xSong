package xyz.x91m0n.oxsong.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import xyz.x91m0n.oxsong.data.prefs.ControlsAnimStyle
import xyz.x91m0n.oxsong.data.prefs.CoverSwitchStyle
import xyz.x91m0n.oxsong.data.prefs.UiMode
import xyz.x91m0n.oxsong.playback.PlaybackUiState
import xyz.x91m0n.oxsong.playback.RepeatModeUi
import xyz.x91m0n.oxsong.playback.SleepTimerMode
import xyz.x91m0n.oxsong.ui.components.AlbumArtThumb
import xyz.x91m0n.oxsong.ui.components.MotionPresets
import xyz.x91m0n.oxsong.ui.components.SleekSeekBar
import xyz.x91m0n.oxsong.ui.components.SnowfallOverlay
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.components.WaveformSeekBar
import xyz.x91m0n.oxsong.ui.components.formatTimeMs
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    uiMode: UiMode,
    positionMsFlow: StateFlow<Long>,
    waveformBarsFlow: StateFlow<FloatArray>,
    artistPhotoUrl: String?,
    showWaveform: Boolean,
    showSnow: Boolean,
    dominantBackdropColor: Color?,
    onCollapse: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onSeek: (Long) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onOpenShuffleSettings: () -> Unit,
    onStartArtistWave: () -> Unit,
    onCycleAbLoop: () -> Unit,
    onSetSpeedPitch: (Float, Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenStreamInspector: () -> Unit,
    onImportLrc: () -> Unit,
    onRefreshLyricsOnline: () -> Unit,
    onOpenLyricsEditor: () -> Unit = {},
    onOpenAnimationLab: () -> Unit = {},
    coverSwitchStyle: CoverSwitchStyle = CoverSwitchStyle.CUBIC_GLIDE,
    controlsAnimStyle: ControlsAnimStyle = ControlsAnimStyle.SLIDE_MORPH,
    animSpeedScale: Float = 1.0f,
    onCoverBoundsChanged: (Rect) -> Unit = {},
    hideActiveCoverProvider: () -> Boolean = { false },
    isExpanded: Boolean = true,
    onDragExpandDelta: (dyPx: Float, containerHeightPx: Float) -> Unit = { _, _ -> },
    onDragExpandEnd: (velocityYPx: Float) -> Unit = {}
) {
    val track = state.currentTrack ?: return
    val pal = LocalOxPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMinimal = uiMode == UiMode.MINIMAL
    var containerHeightPx by remember { mutableFloatStateOf(1f) }

    val topTintTarget = if (!isMinimal && !pal.isLight && dominantBackdropColor != null) {
        dominantBackdropColor.copy(alpha = 0.42f)
    } else {
        pal.surfaceElevated.copy(alpha = if (isMinimal) 0.14f else if (pal.isLight) 0.65f else 0.30f)
    }
    // Keep as State<Color> so drawBehind reads it strictly in draw phase (0 recompositions!)
    val topTintState = animateColorAsState(topTintTarget, tween(340), label = "npTint")

    var karaokeOpen by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isExpanded) {
        if (!isExpanded) karaokeOpen = false
    }

    // Real 1:1 finger-tracking HorizontalPager with 3 pages preloaded each side!
    val queueSize = state.queue.size.coerceAtLeast(1)
    val safeTargetIdx = state.currentIndex.coerceIn(0, queueSize - 1)
    val pagerState = rememberPagerState(
        initialPage = safeTargetIdx,
        pageCount = { queueSize }
    )
    var isSyncingFromPlayer by remember { mutableStateOf(false) }
    var pendingDirection by remember { mutableIntStateOf(1) }
    var buttonTargetPage by remember { mutableStateOf<Int?>(null) }

    fun handleNextTap() {
        if (queueSize <= 1) {
            pendingDirection = 1
            onNext()
            return
        }
        val nextPage = (state.currentIndex + 1) % queueSize
        pendingDirection = 1
        buttonTargetPage = nextPage
        onJumpToQueueIndex(nextPage)
        scope.launch {
            pagerState.animateScrollToPage(
                nextPage,
                animationSpec = MotionPresets.pagerScrollSpec(coverSwitchStyle, animSpeedScale)
            )
        }
    }

    fun handlePrevTap() {
        if (positionMsFlow.value > 3_500L || queueSize <= 1) {
            pendingDirection = -1
            onPrev()
            return
        }
        val prevPage = if (state.currentIndex > 0) state.currentIndex - 1 else queueSize - 1
        pendingDirection = -1
        buttonTargetPage = prevPage
        onJumpToQueueIndex(prevPage)
        scope.launch {
            pagerState.animateScrollToPage(
                prevPage,
                animationSpec = MotionPresets.pagerScrollSpec(coverSwitchStyle, animSpeedScale)
            )
        }
    }

    LaunchedEffect(safeTargetIdx, queueSize) {
        if (buttonTargetPage == safeTargetIdx) {
            if (pagerState.currentPage == safeTargetIdx) buttonTargetPage = null
            return@LaunchedEffect
        }
        if (pagerState.targetPage == safeTargetIdx && pagerState.currentPage == safeTargetIdx) return@LaunchedEffect
        if (pagerState.currentPage != safeTargetIdx && safeTargetIdx in 0 until queueSize) {
            isSyncingFromPlayer = true
            pendingDirection = if (safeTargetIdx >= pagerState.currentPage) 1 else -1
            runCatching {
                val dist = (pagerState.currentPage - safeTargetIdx).absoluteValue
                if (dist <= 2) {
                    pagerState.animateScrollToPage(
                        safeTargetIdx,
                        animationSpec = MotionPresets.pagerScrollSpec(coverSwitchStyle, animSpeedScale)
                    )
                } else {
                    pagerState.scrollToPage(safeTargetIdx)
                }
            }
            isSyncingFromPlayer = false
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        if (buttonTargetPage == pagerState.settledPage) {
            buttonTargetPage = null
            return@LaunchedEffect
        }
        if (!isSyncingFromPlayer &&
            state.queue.isNotEmpty() &&
            pagerState.settledPage != state.currentIndex &&
            pagerState.settledPage in state.queue.indices
        ) {
            pendingDirection = if (pagerState.settledPage >= state.currentIndex) 1 else -1
            onJumpToQueueIndex(pagerState.settledPage)
        }
    }

    val playCorner by animateDpAsState(
        targetValue = when (controlsAnimStyle) {
            ControlsAnimStyle.CRISP_MINIMAL -> 36.dp
            ControlsAnimStyle.BOUNCY_TACTILE -> if (state.isPlaying) 22.dp else 36.dp
            else -> if (state.isPlaying) 24.dp else 36.dp
        },
        animationSpec = when (controlsAnimStyle) {
            ControlsAnimStyle.CRISP_MINIMAL -> tween(MotionPresets.scaledMs(90, animSpeedScale))
            ControlsAnimStyle.BOUNCY_TACTILE -> spring(
                dampingRatio = 0.56f,
                stiffness = MotionPresets.scaledStiffness(Spring.StiffnessMedium, animSpeedScale)
            )
            else -> spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = MotionPresets.scaledStiffness(Spring.StiffnessMediumLow, animSpeedScale)
            )
        },
        label = "playCorner"
    )
    val favScale by animateFloatAsState(
        targetValue = if (track.isFavorite) {
            if (controlsAnimStyle == ControlsAnimStyle.BOUNCY_TACTILE) 1.28f else 1.18f
        } else 1f,
        animationSpec = spring(
            dampingRatio = if (controlsAnimStyle == ControlsAnimStyle.BOUNCY_TACTILE) 0.52f else Spring.DampingRatioMediumBouncy,
            stiffness = MotionPresets.scaledStiffness(Spring.StiffnessMedium, animSpeedScale)
        ),
        label = "favScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height.toFloat().coerceAtLeast(1f) }
            .drawBehind {
                drawRect(pal.background)
                drawRect(
                    Brush.verticalGradient(
                        listOf(topTintState.value, pal.background, pal.background)
                    )
                )
            }
            .then(
                if (isExpanded) {
                    Modifier.pointerInput(Unit) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                onDragExpandDelta(dragAmount, containerHeightPx)
                            },
                            onDragEnd = {
                                onDragExpandEnd(tracker.calculateVelocity().y)
                            },
                            onDragCancel = {
                                onDragExpandEnd(0f)
                            }
                        )
                    }
                } else Modifier
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SnowfallOverlay(color = pal.snowColor, visible = showSnow && !isMinimal && !karaokeOpen && isExpanded)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileBox(onClick = onCollapse, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Свернуть", tint = pal.textPrimary, modifier = Modifier.size(28.dp))
                }
                Text(
                    text = if (isMinimal) "" else state.source.displayBadge,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = pal.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                TactileBox(onClick = onOpenQueue, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Очередь", tint = pal.textPrimary, modifier = Modifier.size(22.dp))
                }
            }

            // Butter-smooth 1:1 HorizontalPager for Covers (1 neighbor page mounted each side; 5 cached in Coil)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { page -> state.queue.getOrNull(page)?.track?.id ?: page },
                contentPadding = PaddingValues(horizontal = 24.dp),
                pageSpacing = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val pageTrack = state.queue.getOrNull(page)?.track ?: track
                val signedOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .then(
                            if (page == safeTargetIdx) {
                                Modifier.onGloballyPositioned { coords ->
                                    val bounds = coords.boundsInRoot()
                                    if (!bounds.isEmpty) onCoverBoundsChanged(bounds)
                                }
                            } else Modifier
                        )
                        .graphicsLayer {
                            MotionPresets.applyCoverTransform(this, coverSwitchStyle, signedOffset)
                            if (hideActiveCoverProvider() && page == safeTargetIdx) alpha = 0f
                        }
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(22.dp))
                ) {
                    AlbumArtThumb(
                        uri = pageTrack.albumArtUri,
                        contentUri = pageTrack.contentUri,
                        trackId = pageTrack.id,
                        size = 400.dp,
                        cornerRadius = 22.dp,
                        sizePx = 720,
                        crossfadeMs = 0,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Track Info Row with cached Deezer Artist Avatar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isMinimal) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(pal.surfaceElevated)
                            .border(1.dp, pal.hairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = pal.textMuted, modifier = Modifier.size(22.dp))
                        val avatarModel = artistPhotoUrl?.takeIf { it.isNotBlank() }
                        if (avatarModel != null) {
                            val req = remember(avatarModel) {
                                ImageRequest.Builder(context)
                                    .data(avatarModel)
                                    .size(160, 160)
                                    .allowRgb565(true)
                                    .memoryCacheKey("artist_$avatarModel")
                                    .diskCacheKey("artist_$avatarModel")
                                    .build()
                            }
                            AsyncImage(model = req, contentDescription = track.artist, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                }

                AnimatedContent(
                    targetState = track.id,
                    transitionSpec = { MotionPresets.trackTextTransition(controlsAnimStyle, pendingDirection, animSpeedScale) },
                    modifier = Modifier.weight(1f),
                    label = "npTrackText"
                ) { _ ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = pal.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TactileBox(onClick = { showMoreSheet = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Ещё", tint = pal.textSecondary)
                }
            }

            // Seekbar
            Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                SeekSection(
                    state = state,
                    positionMsFlow = positionMsFlow,
                    waveformBarsFlow = waveformBarsFlow,
                    showWaveform = showWaveform,
                    isExpanded = isExpanded,
                    onSeek = onSeek
                )
            }

            // Expressive Transport Row — NO DISLIKE BUTTON! Live in-place Shuffle toggle!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = onToggleShuffle,
                            onLongClick = onOpenShuffleSettings
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Перемешать",
                        tint = if (state.shuffleEnabled) pal.accent else pal.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
                TactileBox(onClick = { handlePrevTap() }, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Назад", tint = pal.textPrimary, modifier = Modifier.size(34.dp))
                }
                TactileBox(
                    onClick = onTogglePlay,
                    pressedScale = 0.92f,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(playCorner))
                        .background(pal.accent)
                ) {
                    AnimatedContent(
                        targetState = state.isPlaying,
                        transitionSpec = { MotionPresets.playIconSpec(controlsAnimStyle, animSpeedScale) },
                        label = "npPlayPause"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playing) "Пауза" else "Играть",
                            tint = pal.onAccent,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                TactileBox(onClick = { handleNextTap() }, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Далее", tint = pal.textPrimary, modifier = Modifier.size(34.dp))
                }
                TactileBox(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = favScale
                            scaleY = favScale
                        }
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Нравится",
                        tint = if (track.isFavorite) pal.danger else pal.textSecondary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            if (!isMinimal) {
                // 2 Quiet Balanced Pill Controls: Karaoke Lyrics | Subtle Format Info
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControlPill(
                        icon = Icons.Default.ChatBubbleOutline,
                        label = "Текст",
                        active = karaokeOpen,
                        onClick = { karaokeOpen = true },
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1.75f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenStreamInspector)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.formatBadge,
                            fontFamily = OxMonoFont,
                            fontSize = 10.sp,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }
        }

        // Fullscreen Word-by-Word Karaoke Lyrics Overlay
        AnimatedVisibility(
            visible = karaokeOpen,
            enter = slideInVertically(tween(260)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(180))
        ) {
            KaraokeLyricsScreen(
                state = state,
                positionMsFlow = positionMsFlow,
                dominantBackdropColor = dominantBackdropColor,
                onClose = { karaokeOpen = false },
                onTogglePlay = onTogglePlay,
                onSeek = onSeek,
                onRefreshOnline = onRefreshLyricsOnline,
                onImportLrc = onImportLrc,
                onEditLyrics = onOpenLyricsEditor
            )
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = pal.surface,
            contentColor = pal.textPrimary
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Инструменты трека", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary, modifier = Modifier.padding(bottom = 8.dp))
                SheetActionRow(Icons.Default.ChatBubbleOutline, "Текст (караоке по словам)", "Со сменой вывода звука Bluetooth/колонка") { showMoreSheet = false; karaokeOpen = true }
                SheetActionRow(Icons.Default.Edit, "Редактор текста", "Правка строк и синхронизация таймингов") { showMoreSheet = false; onOpenLyricsEditor() }
                SheetActionRow(Icons.Default.Animation, "Лаборатория анимаций (Sandbox)", "Выбрать переходы, свайпы и скорость") { showMoreSheet = false; onOpenAnimationLab() }
                SheetActionRow(
                    if (state.repeatMode == RepeatModeUi.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    "Повтор треков",
                    when (state.repeatMode) {
                        RepeatModeUi.OFF -> "Выключен"
                        RepeatModeUi.ALL -> "Повторять очередь"
                        RepeatModeUi.ONE -> "Повторять один трек"
                    }
                ) { onCycleRepeat() }
                SheetActionRow(Icons.Default.Shuffle, "Настройки перемешивания", "Режим: ${state.shuffleMode.titleRu}") { showMoreSheet = false; onOpenShuffleSettings() }
                SheetActionRow(Icons.Default.Repeat, "A-B повтор", when {
                    state.abLoopA == null -> "Зациклить отрезок трека"
                    state.abLoopB == null -> "A: ${formatTimeMs(state.abLoopA)} — нажмите для B"
                    else -> "${formatTimeMs(state.abLoopA)} → ${formatTimeMs(state.abLoopB)}"
                }) { onCycleAbLoop(); showMoreSheet = false }
                SheetActionRow(Icons.Default.Speed, "Скорость и тональность", "%.2fx · Pitch %.2fx".format(state.speed, state.pitch)) { showMoreSheet = false; showSpeedDialog = true }
                SheetActionRow(Icons.Default.Bedtime, "Таймер сна", if (state.sleepTimerMode == SleepTimerMode.OFF) "Выключен" else "Активен") { showMoreSheet = false; showSleepDialog = true }
                SheetActionRow(Icons.Default.Equalizer, "Эквалайзер 10-Band", if (state.eqEnabled) "Вкл · ${state.eqPresetName}" else "Выключен") { showMoreSheet = false; onOpenEqualizer() }
                SheetActionRow(Icons.Default.Info, "Сведения о файле", state.formatBadge) { showMoreSheet = false; onOpenStreamInspector() }
                SheetActionRow(Icons.Default.Refresh, "Обновить текст из интернета", "Поиск через LRCLIB") { showMoreSheet = false; karaokeOpen = true; onRefreshLyricsOnline() }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showSpeedDialog) {
        var speed by remember { mutableFloatStateOf(state.speed) }
        var pitch by remember { mutableFloatStateOf(state.pitch) }
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = pal.surfaceElevated,
            titleContentColor = pal.textPrimary,
            title = { Text("Скорость и тональность") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Скорость: %.2fx".format(speed), fontFamily = OxMonoFont, color = pal.textPrimary)
                    Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..2.0f)
                    Text("Тональность: %.2fx".format(pitch), fontFamily = OxMonoFont, color = pal.textPrimary)
                    Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.5f..2.0f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { speed = 1f; pitch = 1f }) { Text("Normal", color = pal.accent) }
                        TextButton(onClick = { speed = 0.85f; pitch = 0.88f }) { Text("Slowed", color = pal.accent) }
                        TextButton(onClick = { speed = 1.25f; pitch = 1.18f }) { Text("Nightcore", color = pal.accent) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onSetSpeedPitch(speed, pitch); showSpeedDialog = false }) { Text("Применить", color = pal.accent) } },
            dismissButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("Отмена", color = pal.textSecondary) } }
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = pal.surfaceElevated,
            titleContentColor = pal.textPrimary,
            title = { Text("Таймер сна") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0 to "Выключить", 15 to "15 минут", 30 to "30 минут", 45 to "45 минут", 60 to "60 минут").forEach { (min, label) ->
                        TextButton(onClick = { onSetSleepMinutes(min); showSleepDialog = false }, modifier = Modifier.fillMaxWidth()) { Text(label, color = pal.textPrimary) }
                    }
                    TextButton(onClick = { onSetSleepEndOfTrack(); showSleepDialog = false }, modifier = Modifier.fillMaxWidth()) { Text("До конца текущего трека", color = pal.accent) }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Закрыть", color = pal.textSecondary) } }
        )
    }
}

@Composable
private fun ControlPill(icon: ImageVector, label: String?, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalOxPalette.current
    TactileBox(
        onClick = onClick,
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) pal.accent.copy(alpha = 0.16f) else pal.surface)
            .border(1.dp, if (active) pal.accent.copy(alpha = 0.55f) else pal.hairline, RoundedCornerShape(999.dp))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = label, tint = if (active) pal.accent else pal.textSecondary, modifier = Modifier.size(19.dp))
            if (label != null) {
                Text(label, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, color = if (active) pal.accent else pal.textSecondary)
            }
        }
    }
}

@Composable
private fun SeekSection(
    state: PlaybackUiState,
    positionMsFlow: StateFlow<Long>,
    waveformBarsFlow: StateFlow<FloatArray>,
    showWaveform: Boolean,
    isExpanded: Boolean,
    onSeek: (Long) -> Unit
) {
    val pal = LocalOxPalette.current
    val posMs = if (isExpanded) positionMsFlow.collectAsState().value else positionMsFlow.value
    val duration = state.durationMs.coerceAtLeast(1L)
    val progress = (posMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val abStart = state.abLoopA?.let { (it.toFloat() / duration.toFloat()).coerceIn(0f, 1f) }
    val abEnd = state.abLoopB?.let { (it.toFloat() / duration.toFloat()).coerceIn(0f, 1f) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showWaveform) {
            val bars by waveformBarsFlow.collectAsState()
            WaveformSeekBar(
                bars = bars,
                progress = progress,
                accentColor = pal.accent,
                inactiveColor = pal.textMuted.copy(alpha = 0.35f),
                abStart = abStart,
                abEnd = abEnd,
                abHighlightColor = pal.secondary,
                onSeek = { pct -> onSeek((pct * duration).toLong()) }
            )
        } else {
            SleekSeekBar(
                progress = progress,
                accentColor = pal.textPrimary,
                trackColor = pal.textMuted.copy(alpha = 0.28f),
                abStart = abStart,
                abEnd = abEnd,
                abHighlightColor = pal.secondary,
                onSeek = { pct -> onSeek((pct * duration).toLong()) }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTimeMs(posMs), fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.textSecondary)
            Text(formatTimeMs(duration), fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.textSecondary)
        }
    }
}

@Composable
private fun SheetActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val pal = LocalOxPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = pal.accent, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
        }
    }
}
