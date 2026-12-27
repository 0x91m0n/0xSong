package xyz.x91m0n.oxsong.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Spring-animated press container giving every button tactile physical feedback.
 */
@Composable
fun TactileBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.90f,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tactileScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Clean, minimal, silky-smooth scrub bar (no fake jagged visualizer bars).
 * Expands softly when touched or dragged, supports both tap and drag seeking.
 */
@Composable
fun SleekSeekBar(
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    abStart: Float? = null,
    abEnd: Float? = null,
    abHighlightColor: Color = Color(0xFF6EE7B7),
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragProgress by remember { mutableStateOf<Float?>(null) }
    val isDragging = dragProgress != null
    val display = (dragProgress ?: progress).coerceIn(0f, 1f)

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 7.dp else 4.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "seekTrackH"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 5.5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "seekThumbR"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragProgress = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragProgress = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragProgress?.let(onSeek)
                        dragProgress = null
                    },
                    onDragCancel = { dragProgress = null }
                )
            }
    ) {
        val h = trackHeight.toPx()
        val cy = size.height / 2f
        val r = CornerRadius(h / 2f, h / 2f)

        // Inactive background track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, cy - h / 2f),
            size = Size(size.width, h),
            cornerRadius = r
        )

        // Optional A-B loop segment highlight
        if (abStart != null && abEnd != null && abEnd > abStart) {
            val ax = abStart.coerceIn(0f, 1f) * size.width
            val bx = abEnd.coerceIn(0f, 1f) * size.width
            drawRoundRect(
                color = abHighlightColor.copy(alpha = 0.45f),
                topLeft = Offset(ax, cy - h / 2f),
                size = Size((bx - ax).coerceAtLeast(2f), h),
                cornerRadius = r
            )
        }

        // Active filled track
        val activeW = (display * size.width).coerceIn(0f, size.width)
        if (activeW > 0f) {
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(0f, cy - h / 2f),
                size = Size(activeW, h),
                cornerRadius = r
            )
        }

        // Smooth circular thumb
        drawCircle(
            color = accentColor,
            radius = thumbRadius.toPx(),
            center = Offset(activeW.coerceIn(thumbRadius.toPx(), (size.width - thumbRadius.toPx()).coerceAtLeast(thumbRadius.toPx())), cy)
        )
    }
}
