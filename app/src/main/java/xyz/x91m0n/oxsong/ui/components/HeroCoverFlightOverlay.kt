package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette

/**
 * Shared-element-style floating cover art flight rendered at fixed [toRect] size and moved
 * strictly in draw-phase via GPU [graphicsLayer] matrix transform (zero recompositions, zero
 * layout passes, and always binds live [track] so collapsing never shows a stale cover).
 *
 * Uses scale-compensated corner radius and hairline border strictly in draw-phase so visual
 * rounding stays constant and matches [fromCornerDp]/[toCornerDp] pixel-for-pixel at handoff.
 * Stays at solid alpha = 1f for the entire active flight range (0.001f..0.999f) matching
 * [hideCoverLambda] so there is NEVER a frame where both real and flying covers are hidden.
 */
@Composable
fun HeroCoverFlightOverlay(
    track: TrackEntity?,
    fromRect: Rect?,
    toRect: Rect?,
    fromCornerDp: Dp,
    toCornerDp: Dp,
    progressProvider: () -> Float
) {
    if (track == null || fromRect == null || toRect == null || fromRect.isEmpty || toRect.isEmpty) {
        return
    }
    val pal = LocalOxPalette.current
    val density = LocalDensity.current
    val toW = toRect.width.coerceAtLeast(1f)
    val toH = toRect.height.coerceAtLeast(1f)
    val widthDp = with(density) { toW.toDp() }
    val heightDp = with(density) { toH.toDp() }
    val fromCornerPx = with(density) { fromCornerDp.toPx() }
    val toCornerPx = with(density) { toCornerDp.toPx() }
    val hairlinePx = with(density) { 1.dp.toPx() }
    val maxCornerPx = minOf(toW, toH) * 0.5f

    Box(
        modifier = Modifier
            .size(width = widthDp, height = heightDp)
            .graphicsLayer {
                val p = progressProvider().coerceIn(0f, 1f)
                if (p <= 0.001f || p >= 0.999f) {
                    alpha = 0f
                    translationX = 0f
                    translationY = -10_000f
                    return@graphicsLayer
                }
                transformOrigin = TransformOrigin(0f, 0f)
                val leftPx = lerp(fromRect.left, toRect.left, p)
                val topPx = lerp(fromRect.top, toRect.top, p)
                val widthPx = lerp(fromRect.width, toRect.width, p).coerceAtLeast(1f)
                val heightPx = lerp(fromRect.height, toRect.height, p).coerceAtLeast(1f)
                val scale = (widthPx / toW).coerceAtLeast(0.05f)
                val visualCornerPx = lerp(fromCornerPx, toCornerPx, p)
                val compensatedCornerPx = (visualCornerPx / scale).coerceIn(0f, maxCornerPx)
                translationX = leftPx
                translationY = topPx
                scaleX = widthPx / toW
                scaleY = heightPx / toH
                shape = RoundedCornerShape(compensatedCornerPx)
                clip = true
                alpha = 1f
            }
            .drawWithContent {
                drawContent()
                val p = progressProvider().coerceIn(0f, 1f)
                if (p <= 0.001f || p >= 0.999f) return@drawWithContent
                val widthPx = lerp(fromRect.width, toRect.width, p).coerceAtLeast(1f)
                val scale = (widthPx / toW).coerceAtLeast(0.05f)
                val visualCornerPx = lerp(fromCornerPx, toCornerPx, p)
                val compensatedCornerPx = (visualCornerPx / scale).coerceIn(0f, maxCornerPx)
                val strokePx = hairlinePx / scale
                val halfStroke = strokePx * 0.5f
                val borderCorner = (compensatedCornerPx - halfStroke).coerceAtLeast(0f)
                drawRoundRect(
                    color = pal.hairline,
                    topLeft = Offset(halfStroke, halfStroke),
                    size = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(borderCorner, borderCorner),
                    style = Stroke(width = strokePx)
                )
            }
    ) {
        AlbumArtThumb(
            uri = track.albumArtUri,
            contentUri = track.contentUri,
            trackId = track.id,
            size = maxOf(widthDp, heightDp),
            cornerRadius = 0.dp,
            sizePx = 720,
            crossfadeMs = 0,
            modifier = Modifier.fillMaxSize()
        )
    }
}
