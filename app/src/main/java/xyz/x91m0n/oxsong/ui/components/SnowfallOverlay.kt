package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

private data class SnowFlake(
    val baseX: Float,
    val startY: Float,
    val speedY: Float,
    val radiusDp: Float,
    val alpha: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float
)

/**
 * Lightweight, throttled (~31 FPS) Draw-phase-only snowfall overlay.
 * Keeps its Canvas mounted when hidden and simply pauses the coroutine loop to avoid
 * mount/unmount flicker during rapid tab or player transitions.
 */
@Composable
fun SnowfallOverlay(
    color: Color,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val flakes = remember {
        val rng = Random(2027)
        List(22) {
            SnowFlake(
                baseX = rng.nextFloat(),
                startY = rng.nextFloat(),
                speedY = 0.020f + rng.nextFloat() * 0.032f,
                radiusDp = 1.1f + rng.nextFloat() * 1.9f,
                alpha = 0.16f + rng.nextFloat() * 0.24f,
                swayAmp = 0.010f + rng.nextFloat() * 0.018f,
                swayFreq = 0.45f + rng.nextFloat() * 0.8f,
                phase = rng.nextFloat() * 6.283f
            )
        }
    }

    val elapsedMs = remember { mutableLongStateOf(0L) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val base = elapsedMs.longValue
        val start = System.currentTimeMillis()
        while (true) {
            delay(32L)
            elapsedMs.longValue = base + (System.currentTimeMillis() - start)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!visible) return@Canvas
        val t = elapsedMs.longValue / 1000f
        val w = size.width
        val h = size.height
        val d = density
        for (i in flakes.indices) {
            val f = flakes[i]
            val yNorm = (f.startY + t * f.speedY) % 1.08f - 0.04f
            val xNorm = (f.baseX + sin(t * f.swayFreq + f.phase) * f.swayAmp).coerceIn(0f, 1f)
            drawCircle(
                color = color.copy(alpha = f.alpha),
                radius = f.radiusDp * d,
                center = Offset(xNorm * w, yNorm * h)
            )
        }
    }
}
