package xyz.x91m0n.oxsong.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.flow.StateFlow
import xyz.x91m0n.oxsong.playback.PlaybackUiState
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import kotlin.math.absoluteValue

/**
 * Floating rounded pill mini-player with 1:1 horizontal swipe track switching.
 * No Heart/Like button in collapsed state — clean cover + title/artist pager + Play/Pause.
 * Reads [positionMsFlow] strictly inside [MiniProgressLine] so parents never recompose.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    positionMsFlow: StateFlow<Long>,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onCoverBoundsChanged: (Rect) -> Unit = {},
    hideCoverProvider: () -> Boolean = { false },
    showSourceStrip: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack ?: return
    val pal = LocalOxPalette.current

    val queueSize = state.queue.size.coerceAtLeast(1)
    val safeTargetIdx = state.currentIndex.coerceIn(0, queueSize - 1)
    val pagerState = rememberPagerState(
        initialPage = safeTargetIdx,
        pageCount = { queueSize }
    )
    var isSyncingFromPlayer by remember { mutableStateOf(false) }

    LaunchedEffect(safeTargetIdx, queueSize) {
        if (pagerState.currentPage != safeTargetIdx && safeTargetIdx in 0 until queueSize) {
            isSyncingFromPlayer = true
            runCatching {
                val dist = (pagerState.currentPage - safeTargetIdx).absoluteValue
                if (dist <= 2) pagerState.animateScrollToPage(safeTargetIdx, animationSpec = tween(220))
                else pagerState.scrollToPage(safeTargetIdx)
            }
            isSyncingFromPlayer = false
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        if (!isSyncingFromPlayer &&
            state.queue.isNotEmpty() &&
            pagerState.settledPage != state.currentIndex &&
            pagerState.settledPage in state.queue.indices
        ) {
            onJumpToQueueIndex(pagerState.settledPage)
        }
    }

    val isNewYear = pal.isNewYear
    val borderColor = if (isNewYear) Color(0xFFB8DCF5).copy(alpha = 0.34f) else pal.hairline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = if (isNewYear) 10.dp else 6.dp,
                bottom = 6.dp
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(pal.surfaceElevated)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount < -18f) onExpand()
                    }
                }
                .clickable(onClick = onExpand)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (showSourceStrip) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 12.dp,
                                end = 6.dp,
                                top = if (isNewYear) 10.dp else 6.dp,
                                bottom = 2.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(pal.accent)
                        )
                        Spacer(Modifier.width(7.dp))
                        val counter = if (state.queue.isNotEmpty() && state.currentIndex >= 0) {
                            " · ${state.currentIndex + 1}/${state.queue.size}"
                        } else ""
                        Text(
                            text = "${state.source.displayBadge}$counter",
                            fontFamily = OxMonoFont,
                            fontSize = 11.sp,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (onDismiss != null) {
                            TactileBox(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Закрыть плеер",
                                    tint = pal.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(1.dp)
                            .background(pal.hairline.copy(alpha = 0.6f))
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 10.dp,
                            end = 6.dp,
                            top = when {
                                showSourceStrip -> 4.dp
                                isNewYear -> 11.dp
                                else -> 8.dp
                            },
                            bottom = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        key = { page -> state.queue.getOrNull(page)?.track?.id ?: page },
                        modifier = Modifier.weight(1f)
                    ) { page ->
                        val pageTrack = state.queue.getOrNull(page)?.track ?: track
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtThumb(
                                uri = pageTrack.albumArtUri,
                                contentUri = pageTrack.contentUri,
                                trackId = pageTrack.id,
                                size = 44.dp,
                                cornerRadius = 10.dp,
                                sizePx = 160,
                                modifier = if (page == safeTargetIdx) {
                                    Modifier
                                        .onGloballyPositioned { coords ->
                                            val bounds = coords.boundsInRoot()
                                            if (!bounds.isEmpty) onCoverBoundsChanged(bounds)
                                        }
                                        .graphicsLayer { alpha = if (hideCoverProvider()) 0f else 1f }
                                } else Modifier
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pageTrack.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = pal.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pageTrack.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = pal.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    TactileBox(onClick = onTogglePlay, modifier = Modifier.size(44.dp)) {
                        AnimatedContent(
                            targetState = state.isPlaying,
                            transitionSpec = {
                                (fadeIn(tween(130)) + scaleIn(tween(130), 0.78f)) togetherWith
                                    (fadeOut(tween(90)) + scaleOut(tween(90), 0.78f))
                            },
                            label = "miniPlayIcon"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (playing) "Пауза" else "Играть",
                                tint = pal.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                MiniProgressLine(positionMsFlow = positionMsFlow, durationMs = state.durationMs)
            }
        }

        // Sculpted 3D snow cap draped along the top edge & rounded corners (New Year themes)
        if (isNewYear) {
            MiniPlayerSnowCap(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 2.dp)
                    .graphicsLayer { translationY = (-9.5f * density) }
            )
        }
    }
}

@Composable
private fun MiniProgressLine(positionMsFlow: StateFlow<Long>, durationMs: Long) {
    val pal = LocalOxPalette.current
    val posMs by positionMsFlow.collectAsState()
    val progress = if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(pal.hairline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(2.dp)
                .background(pal.accent)
        )
    }
}
