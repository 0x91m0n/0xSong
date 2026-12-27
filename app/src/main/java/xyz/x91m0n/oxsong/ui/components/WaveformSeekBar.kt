package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

@Composable
fun WaveformSeekBar(
    bars: FloatArray,
    progress: Float,
    accentColor: Color,
    inactiveColor: Color = Color.White.copy(alpha = 0.25f),
    abStart: Float? = null,
    abEnd: Float? = null,
    abHighlightColor: Color = Color(0xFF6EE7B7),
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragProgress by remember { mutableStateOf<Float?>(null) }
    val displayProgress = (dragProgress ?: progress).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pct = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeek(pct)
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
        val count = bars.size.coerceAtLeast(1)
        val gap = 2.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1.5f)
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val pct = i.toFloat() / count.toFloat()
            val amp = bars[i].coerceIn(0.12f, 1f)
            val barHeight = (size.height * amp).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            val y = centerY - barHeight / 2f

            val inAb = abStart != null && abEnd != null && pct in abStart..abEnd
            val color = when {
                inAb && pct <= displayProgress -> abHighlightColor
                inAb -> abHighlightColor.copy(alpha = 0.40f)
                pct <= displayProgress -> accentColor
                else -> inactiveColor
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }

        // Markers for A and B points
        abStart?.let { a ->
            val x = (a * size.width).coerceIn(0f, size.width)
            drawLine(
                color = abHighlightColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
        abEnd?.let { b ->
            val x = (b * size.width).coerceIn(0f, size.width)
            drawLine(
                color = abHighlightColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}
