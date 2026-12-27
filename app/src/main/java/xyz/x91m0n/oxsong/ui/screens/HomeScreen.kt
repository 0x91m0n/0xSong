package xyz.x91m0n.oxsong.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import xyz.x91m0n.oxsong.data.db.ShuffleDeckMetaEntity
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.prefs.ControlsAnimStyle
import xyz.x91m0n.oxsong.data.prefs.HomeSwipeStyle
import xyz.x91m0n.oxsong.data.prefs.UiMode
import xyz.x91m0n.oxsong.domain.mixes.SmartMix
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode
import xyz.x91m0n.oxsong.playback.PlaybackUiState
import xyz.x91m0n.oxsong.ui.components.AlbumArtThumb
import xyz.x91m0n.oxsong.ui.components.MotionPresets
import xyz.x91m0n.oxsong.ui.components.SnowfallOverlay
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import kotlin.math.absoluteValue

private val MOOD_CHIPS = listOf(
    "ALL" to "Всё",
    "FLAC" to "Только FLAC",
    "CALM" to "Спокойное",
    "ENERGETIC" to "Бодрое",
    "NIGHT" to "Ночное",
    "FORGOTTEN" to "Давно не слушал"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    tracks: List<TrackEntity>,
    mixes: List<SmartMix>,
    deckMeta: ShuffleDeckMetaEntity?,
    activeShuffleMode: ShuffleMode,
    uiMode: UiMode,
    homeSwipeStyle: HomeSwipeStyle = HomeSwipeStyle.FULL_STAGE_PAGER,
    controlsAnimStyle: ControlsAnimStyle = ControlsAnimStyle.SLIDE_MORPH,
    animSpeedScale: Float = 1.0f,
    isObscured: Boolean = false,
    hideCoverProvider: () -> Boolean = { false },
    showCompilePromptBanner: Boolean = false,
    uncompiledCount: Int = 0,
    cacheCompilingPercent: Int? = null,
    playback: PlaybackUiState,
    positionMsFlow: StateFlow<Long>,
    showSnow: Boolean,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenCacheCompiler: () -> Unit = {},
    onOpenShuffleLab: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    onQuickShuffle: () -> Unit,
    onStartMoodWave: (String) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit = {},
    onToggleCurrentFavorite: () -> Unit,
    onPlayMix: (SmartMix) -> Unit,
    onSelectShuffleModeAndPlay: (ShuffleMode) -> Unit,
    onResetToGeneralWave: () -> Unit = {},
    onCoverBoundsChanged: (Rect) -> Unit = {}
) {
    val pal = LocalOxPalette.current
    val current = playback.currentTrack
    val isWaveActive = current != null && playback.source.isWave
    val isExternalSource = current != null && !playback.source.isWave
    val trackById = remember(tracks) { tracks.associateBy { it.id } }
    val isMinimal = uiMode == UiMode.MINIMAL
    var lastSwipeDirection by remember { mutableIntStateOf(1) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val flacMix = mixes.firstOrNull { it.id == "lossless" }
    val forgottenMix = mixes.firstOrNull { it.id == "forgotten" }
    val rediscoverMix = mixes.firstOrNull { it.id == "rediscover" }

    val auraColor = if (pal.isLight) Color(0xFFD5E6F5) else pal.secondary.copy(alpha = 0.22f)
    val accentGlow = if (pal.isLight) pal.accent.copy(alpha = 0.12f) else pal.accent.copy(alpha = 0.15f)
    val coverSize = if (isMinimal) 196.dp else 160.dp

    val dragOffsetX = remember { Animatable(0f) }
    val dragThresholdPx = with(density) {
        (if (homeSwipeStyle == HomeSwipeStyle.MAGNETIC_SNAP) 44.dp else 68.dp).toPx()
    }

    // Queue-synced HorizontalPager for FULL_STAGE_PAGER mode
    val queueSize = playback.queue.size.coerceAtLeast(1)
    val safeTargetIdx = playback.currentIndex.coerceIn(0, queueSize - 1)
    val homePagerState = rememberPagerState(
        initialPage = safeTargetIdx,
        pageCount = { queueSize }
    )
    var isSyncingFromPlayer by remember { mutableStateOf(false) }

    LaunchedEffect(safeTargetIdx, queueSize, homeSwipeStyle, isObscured) {
        if (homeSwipeStyle != HomeSwipeStyle.FULL_STAGE_PAGER || playback.queue.isEmpty()) return@LaunchedEffect
        if (homePagerState.currentPage != safeTargetIdx && safeTargetIdx in 0 until queueSize) {
            isSyncingFromPlayer = true
            runCatching {
                val dist = (homePagerState.currentPage - safeTargetIdx).absoluteValue
                if (isObscured || dist > 2) {
                    homePagerState.scrollToPage(safeTargetIdx)
                } else {
                    homePagerState.animateScrollToPage(
                        safeTargetIdx,
                        animationSpec = tween(MotionPresets.scaledMs(300, animSpeedScale), easing = MotionPresets.AppleExpoEasing)
                    )
                }
            }
            isSyncingFromPlayer = false
        }
    }

    LaunchedEffect(homePagerState.settledPage, homeSwipeStyle) {
        if (homeSwipeStyle == HomeSwipeStyle.FULL_STAGE_PAGER &&
            !isSyncingFromPlayer &&
            playback.queue.isNotEmpty() &&
            homePagerState.settledPage != playback.currentIndex &&
            homePagerState.settledPage in playback.queue.indices
        ) {
            lastSwipeDirection = if (homePagerState.settledPage > playback.currentIndex) 1 else -1
            onJumpToQueueIndex(homePagerState.settledPage)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                if (isMinimal) {
                    onDrawBehind { drawRect(pal.background) }
                } else {
                    val brush = Brush.radialGradient(
                        colors = listOf(auraColor, accentGlow.copy(alpha = 0.08f), pal.background),
                        radius = 1250f
                    )
                    onDrawBehind {
                        drawRect(pal.background)
                        drawRect(brush)
                    }
                }
            }
    ) {
        SnowfallOverlay(color = pal.snowColor, visible = showSnow && !isMinimal)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 110.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar + Optional New Year Garland + Mood Chips + Opt-in Cache Banner
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = if (pal.isNewYear && !isMinimal) 26.dp else 10.dp,
                            bottom = 10.dp
                        ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TactileBox(
                                onClick = onOpenDrawer,
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(pal.surface.copy(alpha = 0.7f)).border(1.dp, pal.hairline, CircleShape)
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Меню", tint = pal.textPrimary, modifier = Modifier.size(19.dp))
                            }
                            TactileBox(
                                onClick = onOpenThemes,
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(pal.surface.copy(alpha = 0.7f)).border(1.dp, pal.hairline, CircleShape)
                            ) {
                                Icon(Icons.Default.Palette, contentDescription = "Темы", tint = pal.accent, modifier = Modifier.size(18.dp))
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenShuffleLab).padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isMinimal) "0xSong" else "Волна 0x",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isMinimal) pal.textPrimary else pal.accent
                            )
                            Text(
                                text = when {
                                    current != null && playback.queue.isNotEmpty() && !isMinimal ->
                                        "${playback.currentIndex + 1} / ${playback.queue.size}"
                                    deckMeta != null && !isMinimal ->
                                        "${deckMeta.cursor} / ${deckMeta.totalSize}"
                                    else -> activeShuffleMode.titleRu
                                },
                                fontFamily = OxMonoFont,
                                fontSize = 10.sp,
                                color = pal.textSecondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TactileBox(
                                onClick = onOpenCacheCompiler,
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(pal.surface.copy(alpha = 0.7f)).border(
                                    1.dp,
                                    if (cacheCompilingPercent != null) pal.accent.copy(alpha = 0.7f) else pal.hairline,
                                    CircleShape
                                )
                            ) {
                                if (cacheCompilingPercent != null) {
                                    CircularProgressIndicator(
                                        progress = { (cacheCompilingPercent / 100f).coerceIn(0f, 1f) },
                                        strokeWidth = 2.dp,
                                        color = pal.accent,
                                        trackColor = pal.hairline,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Bolt,
                                            contentDescription = "Компиляция кэша",
                                            tint = if (uncompiledCount > 0) pal.accent else pal.textSecondary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        if (uncompiledCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(pal.accent)
                                            )
                                        }
                                    }
                                }
                            }
                            TactileBox(
                                onClick = onOpenSearch,
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(pal.surface.copy(alpha = 0.7f)).border(1.dp, pal.hairline, CircleShape)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Поиск", tint = pal.textPrimary, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }

                // Mood / Vibe Chips (hidden in Minimal mode)
                if (!isMinimal && hasAudioPermission) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MOOD_CHIPS, key = { it.first }) { (key, label) ->
                            val selected = isWaveActive && (playback.source.moodKey ?: "ALL") == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) pal.accent.copy(alpha = 0.18f) else pal.surface.copy(alpha = 0.65f))
                                    .border(1.dp, if (selected) pal.accent.copy(alpha = 0.6f) else pal.hairline, RoundedCornerShape(999.dp))
                                    .clickable { onStartMoodWave(key) }
                                    .padding(horizontal = 13.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) pal.accent else pal.textSecondary
                                )
                            }
                        }
                    }
                }

                if (showCompilePromptBanner && uncompiledCount > 0 && hasAudioPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.accent.copy(alpha = 0.14f))
                            .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenCacheCompiler)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Bolt, null, tint = pal.accent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Новые треки ($uncompiledCount) · Скомпилировать кэш →",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = pal.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Centerpiece Hero Stage — FULL-WIDTH horizontal swipe anywhere in the middle area!
            if (!hasAudioPermission) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).clip(RoundedCornerShape(22.dp)).background(pal.surface).border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp)).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Доступ к библиотеке", style = MaterialTheme.typography.titleMedium, color = pal.textPrimary)
                        Text("Разрешите чтение аудиофайлов для поиска FLAC и MP3 на телефоне.", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary, textAlign = TextAlign.Center)
                        TactileBox(
                            onClick = onRequestPermission,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(pal.accent).padding(horizontal = 18.dp, vertical = 10.dp)
                        ) { Text("Выдать разрешение", style = MaterialTheme.typography.labelLarge, color = pal.onAccent) }
                    }
                }
            } else {
                val usePager = homeSwipeStyle == HomeSwipeStyle.FULL_STAGE_PAGER && playback.queue.isNotEmpty()
                val stageSwipeModifier = if (!usePager) {
                    Modifier.pointerInput(homeSwipeStyle, current?.id, tracks.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { scope.launch { dragOffsetX.stop() } },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    dragOffsetX.snapTo((dragOffsetX.value + dragAmount).coerceIn(-420f, 420f))
                                }
                            },
                            onDragEnd = {
                                val dx = dragOffsetX.value
                                scope.launch {
                                    if (dx < -dragThresholdPx) {
                                        lastSwipeDirection = 1
                                        if (current != null) onNext() else onQuickShuffle()
                                    } else if (dx > dragThresholdPx) {
                                        lastSwipeDirection = -1
                                        if (current != null) onPrev() else onQuickShuffle()
                                    }
                                    dragOffsetX.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = 0.85f,
                                            stiffness = MotionPresets.scaledStiffness(Spring.StiffnessMedium, animSpeedScale)
                                        )
                                    )
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                }
                            }
                        )
                    }
                } else Modifier

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(stageSwipeModifier),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isExternalSource) 12.dp else 16.dp)
                    ) {
                        if (usePager) {
                            HorizontalPager(
                                state = homePagerState,
                                beyondViewportPageCount = 1,
                                key = { page -> playback.queue.getOrNull(page)?.track?.id ?: page },
                                modifier = Modifier.fillMaxWidth()
                            ) { page ->
                                val pageTrack = playback.queue.getOrNull(page)?.track ?: current
                                val signedOffset = (homePagerState.currentPage - page) + homePagerState.currentPageOffsetFraction
                                val t = (1f - signedOffset.absoluteValue.coerceIn(0f, 1f))
                                val itemScale = 0.90f + 0.10f * t
                                val itemAlpha = 0.45f + 0.55f * t

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp)
                                        .graphicsLayer {
                                            scaleX = itemScale
                                            scaleY = itemScale
                                            alpha = itemAlpha
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text(
                                        text = pageTrack?.artist ?: "Волна 0x",
                                        fontSize = if (isMinimal) 26.sp else 30.sp,
                                        lineHeight = 35.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pal.textPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(coverSize)
                                            .then(
                                                if (page == safeTargetIdx) {
                                                    Modifier.onGloballyPositioned { coords ->
                                                        val bounds = coords.boundsInRoot()
                                                        if (!bounds.isEmpty) onCoverBoundsChanged(bounds)
                                                    }
                                                } else Modifier
                                            )
                                            .graphicsLayer {
                                                alpha = if (hideCoverProvider() && page == safeTargetIdx) 0f else 1f
                                            }
                                            .clip(RoundedCornerShape(22.dp))
                                            .border(1.dp, pal.hairline, RoundedCornerShape(22.dp))
                                            .clickable { onExpandNowPlaying() }
                                    ) {
                                        AlbumArtThumb(
                                            uri = pageTrack?.albumArtUri,
                                            contentUri = pageTrack?.contentUri,
                                            trackId = pageTrack?.id,
                                            size = coverSize,
                                            cornerRadius = 22.dp,
                                            sizePx = 720,
                                            crossfadeMs = 0
                                        )
                                    }
                                }
                            }
                        } else {
                            val coverTrack = current ?: tracks.firstOrNull()
                            val dx = dragOffsetX.value
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .graphicsLayer {
                                        when (homeSwipeStyle) {
                                            HomeSwipeStyle.DRAG_TILT_CARD -> {
                                                translationX = dx * 0.9f
                                                rotationZ = (dx / 36f).coerceIn(-9f, 9f)
                                                alpha = 1f - (dx.absoluteValue / 900f).coerceIn(0f, 0.35f)
                                            }
                                            HomeSwipeStyle.SILK_SLIDE -> {
                                                translationX = dx * 0.85f
                                                alpha = 1f - (dx.absoluteValue / 850f).coerceIn(0f, 0.40f)
                                            }
                                            HomeSwipeStyle.CROSSFADE_PULSE -> {
                                                val s = 1f - (dx.absoluteValue / 1800f).coerceIn(0f, 0.08f)
                                                scaleX = s
                                                scaleY = s
                                            }
                                            HomeSwipeStyle.MAGNETIC_SNAP -> {
                                                translationX = dx * 0.45f
                                            }
                                            HomeSwipeStyle.FULL_STAGE_PAGER -> Unit
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                AnimatedContent(
                                    targetState = current?.artist ?: "Волна 0x",
                                    transitionSpec = { MotionPresets.trackTextTransition(controlsAnimStyle, lastSwipeDirection, animSpeedScale) },
                                    label = "heroArtist"
                                ) { heroArtist ->
                                    Text(
                                        text = heroArtist,
                                        fontSize = if (isMinimal) 26.sp else 30.sp,
                                        lineHeight = 35.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pal.textPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(coverSize)
                                        .onGloballyPositioned { coords ->
                                            val bounds = coords.boundsInRoot()
                                            if (!bounds.isEmpty) onCoverBoundsChanged(bounds)
                                        }
                                        .graphicsLayer { alpha = if (hideCoverProvider()) 0f else 1f }
                                        .clip(RoundedCornerShape(22.dp))
                                        .border(1.dp, pal.hairline, RoundedCornerShape(22.dp))
                                        .clickable { if (current != null) onExpandNowPlaying() else onQuickShuffle() }
                                ) {
                                    AnimatedContent(
                                        targetState = coverTrack,
                                        transitionSpec = { MotionPresets.playIconSpec(controlsAnimStyle, animSpeedScale) },
                                        label = "heroArt"
                                    ) { targetTrack ->
                                        AlbumArtThumb(
                                            uri = targetTrack?.albumArtUri,
                                            contentUri = targetTrack?.contentUri,
                                            trackId = targetTrack?.id,
                                            size = coverSize,
                                            cornerRadius = 22.dp,
                                            sizePx = 720,
                                            crossfadeMs = 0
                                        )
                                    }
                                }
                            }
                        }

                        // Signature Transport Pill
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TactileBox(
                                onClick = { if (current != null) onTogglePlay() else onQuickShuffle() },
                                modifier = Modifier.size(50.dp).clip(CircleShape).background(pal.surface.copy(alpha = 0.85f)).border(1.dp, pal.hairline, CircleShape)
                            ) {
                                AnimatedContent(
                                    targetState = current != null && playback.isPlaying,
                                    transitionSpec = { MotionPresets.playIconSpec(controlsAnimStyle, animSpeedScale) },
                                    label = "homePlayIcon"
                                ) { playing ->
                                    Icon(
                                        imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Играть",
                                        tint = pal.textPrimary,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                            }

                            WaveTitlePill(
                                title = current?.title ?: "Запустить перемешивание",
                                positionMsFlow = positionMsFlow,
                                durationMs = playback.durationMs,
                                onClick = { if (current != null) onExpandNowPlaying() else onQuickShuffle() },
                                modifier = Modifier.weight(1f)
                            )

                            TactileBox(
                                onClick = { if (current != null) onToggleCurrentFavorite() else onOpenShuffleLab() },
                                modifier = Modifier.size(50.dp).clip(CircleShape).background(pal.surface.copy(alpha = 0.85f)).border(1.dp, pal.hairline, CircleShape)
                            ) {
                                Icon(
                                    imageVector = when {
                                        current == null -> Icons.Default.Shuffle
                                        current.isFavorite -> Icons.Default.Favorite
                                        else -> Icons.Default.FavoriteBorder
                                    },
                                    contentDescription = "Нравится",
                                    tint = if (current?.isFavorite == true) pal.danger else pal.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        if (!isMinimal) {
                            Text(
                                text = if (current != null) "${playback.formatBadge} · ${activeShuffleMode.titleRu}"
                                else "${tracks.size} треков · ${activeShuffleMode.titleRu}",
                                fontFamily = OxMonoFont,
                                fontSize = 11.sp,
                                color = pal.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }

                        if (isExternalSource) {
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 24.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pal.surface.copy(alpha = 0.88f))
                                    .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                    .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(pal.accent)
                                )
                                Text(
                                    text = playback.source.displayBadge,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = pal.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                TactileBox(
                                    onClick = onResetToGeneralWave,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(pal.surfaceElevated)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Вернуться к общей волне",
                                        tint = pal.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Floating Orb Shelves (clean Russian names, hidden in Minimal mode!)
            if (!isMinimal) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    flacMix?.let { mix ->
                        val t = mix.trackIds.firstNotNullOfOrNull { trackById[it] }
                        item {
                            OrbShelfCard("LOSSLESS", mix.title, "${mix.trackIds.size} тр.", Color(0xFFB5882A), t) { onPlayMix(mix) }
                        }
                    }
                    forgottenMix?.let { mix ->
                        val t = mix.trackIds.firstNotNullOfOrNull { trackById[it] }
                        item {
                            OrbShelfCard("0 ПРОСЛУШ.", mix.title, "${mix.trackIds.size} тр.", Color(0xFF1F6A73), t) { onPlayMix(mix) }
                        }
                    }
                    item {
                        OrbShelfCard("РЕЖИМ", "Чередовать", "Разные артисты", Color(0xFF6B2A6E), tracks.getOrNull(3)) {
                            onSelectShuffleModeAndPlay(ShuffleMode.ANTI_CLUMP_FAIR)
                        }
                    }
                    rediscoverMix?.takeIf { it.trackIds.isNotEmpty() }?.let { mix ->
                        val t = mix.trackIds.firstNotNullOfOrNull { trackById[it] }
                        item {
                            OrbShelfCard("> 30 ДН.", mix.title, "${mix.trackIds.size} тр.", Color(0xFF28488A), t) { onPlayMix(mix) }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WaveTitlePill(title: String, positionMsFlow: StateFlow<Long>, durationMs: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalOxPalette.current
    val posMs by positionMsFlow.collectAsState()
    val progress = if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier.height(50.dp).clip(RoundedCornerShape(999.dp)).background(pal.surface.copy(alpha = 0.85f)).border(1.dp, pal.hairline, RoundedCornerShape(999.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (progress > 0f) {
            Box(modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(progress).fillMaxHeight().background(pal.accent.copy(alpha = 0.22f)))
        }
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 18.dp))
    }
}

@Composable
private fun OrbShelfCard(eyebrow: String, title: String, subtitle: String, glowColor: Color, coverTrack: TrackEntity?, onClick: () -> Unit) {
    val pal = LocalOxPalette.current
    Column(
        modifier = Modifier
            .width(134.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    if (pal.isLight) listOf(pal.surface, glowColor.copy(alpha = 0.16f))
                    else listOf(pal.surface.copy(alpha = 0.55f), glowColor.copy(alpha = 0.50f))
                )
            )
            .border(1.dp, pal.hairline, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        AlbumArtThumb(
            uri = coverTrack?.albumArtUri,
            contentUri = coverTrack?.contentUri,
            trackId = coverTrack?.id,
            size = 62.dp,
            cornerRadius = 14.dp,
            sizePx = 160
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(eyebrow, fontFamily = OxMonoFont, fontSize = 9.sp, color = pal.accent, maxLines = 1)
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(subtitle, fontSize = 10.sp, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
