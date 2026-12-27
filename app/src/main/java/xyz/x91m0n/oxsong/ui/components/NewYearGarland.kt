package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GarlandSprig(
    val start: Offset,
    val lowerEnd: Offset,
    val sideEnd: Offset,
    val isLight: Boolean,
    val snowCenter: Offset?
)

private data class GarlandBulb(
    val anchor: Offset,
    val socketTop: Offset,
    val bulbCenter: Offset,
    val dropPath: Path,
    val color: Color,
    val phase: Float,
    val isCenterStar: Boolean
)

/**
 * Rich, Scandinavian festive New Year garland with double-draped spruce-pine festoon,
 * needle sprigs, snow flecks, and 11 teardrop glass fairy bulbs.
 * All paths & geometry are cached ONCE per layout size via [drawWithCache] — zero Path or
 * Shader allocations per frame, lightweight dual-circle halos instead of radial gradients.
 */
@Composable
fun NewYearGarland(
    wireColor: Color,
    bulbPrimary: Color,
    bulbSecondary: Color,
    active: Boolean = true,
    modifier: Modifier = Modifier
) {
    val bulbPalette = remember(bulbPrimary, bulbSecondary) {
        listOf(
            Color(0xFFFFD97D), // warm gold
            Color(0xFFFF6370), // ruby red
            Color(0xFF5CE0A8), // emerald
            Color(0xFF7AD3FF), // ice blue
            Color(0xFFFFA95E), // amber
            bulbPrimary
        )
    }

    val elapsedMs = remember { mutableLongStateOf(0L) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val base = elapsedMs.longValue
        val start = System.currentTimeMillis()
        while (true) {
            delay(90L) // ~11 FPS silky slow breathing twinkle, negligible GPU wakeup
            elapsedMs.longValue = base + (System.currentTimeMillis() - start)
        }
    }

    val spruceDark = Color(0xFF1E4D3B)
    val spruceLight = Color(0xFF3A725D)
    val goldSocket = Color(0xFFD6AE5E)
    val snowFleck = Color(0xFFF3F8FF)

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val d = density

                fun sagPoint(u: Float, startY: Float, sagY: Float): Offset {
                    val localU = if (u <= 0.5f) u * 2f else (u - 0.5f) * 2f
                    val x = u * (w + 16f) - 8f
                    val arch = 4f * localU * (1f - localU)
                    return Offset(x, startY + arch * sagY)
                }

                val boughPath = Path().apply {
                    val steps = 40
                    val p0 = sagPoint(0f, h * 0.08f, h * 0.44f)
                    moveTo(p0.x, p0.y)
                    for (i in 1..steps) {
                        val p = sagPoint(i.toFloat() / steps, h * 0.08f, h * 0.44f)
                        lineTo(p.x, p.y)
                    }
                }

                val wirePath = Path().apply {
                    val steps = 36
                    val p0 = sagPoint(0f, h * 0.14f, h * 0.50f)
                    moveTo(p0.x, p0.y)
                    for (i in 1..steps) {
                        val p = sagPoint(i.toFloat() / steps, h * 0.14f, h * 0.50f)
                        lineTo(p.x, p.y)
                    }
                }

                val sprigCount = 30
                val sprigs = List(sprigCount + 1) { i ->
                    val u = i.toFloat() / sprigCount
                    val p = sagPoint(u, h * 0.08f, h * 0.44f)
                    val spread = 5.8f * d
                    val angleBase = if (i % 2 == 0) 0.65f else -0.65f
                    GarlandSprig(
                        start = p,
                        lowerEnd = Offset(p.x + sin(angleBase) * spread, p.y + cos(angleBase) * spread),
                        sideEnd = Offset(p.x - sin(angleBase) * spread * 0.85f, p.y + cos(angleBase) * spread * 0.65f),
                        isLight = i % 3 == 0,
                        snowCenter = if (i % 4 == 1) Offset(p.x, p.y - 2.3f * d) else null
                    )
                }

                val bulbCount = 11
                val bw = 3.2f * d
                val bh = 4.6f * d
                val bulbs = List(bulbCount) { i ->
                    val u = (i + 0.5f) / bulbCount
                    val anchor = sagPoint(u, h * 0.14f, h * 0.50f)
                    val cordLen = (if (i % 2 == 0) 5.5f else 8.2f) * d
                    val socketTop = Offset(anchor.x, anchor.y + cordLen)
                    val bulbCenter = Offset(anchor.x, socketTop.y + 5.0f * d)
                    val dropPath = Path().apply {
                        moveTo(anchor.x, socketTop.y + 1.8f * d)
                        cubicTo(
                            anchor.x + bw * 1.15f, socketTop.y + 3.2f * d,
                            anchor.x + bw, socketTop.y + 2.2f * d + bh,
                            anchor.x, socketTop.y + 2.6f * d + bh
                        )
                        cubicTo(
                            anchor.x - bw, socketTop.y + 2.2f * d + bh,
                            anchor.x - bw * 1.15f, socketTop.y + 3.2f * d,
                            anchor.x, socketTop.y + 1.8f * d
                        )
                        close()
                    }
                    GarlandBulb(
                        anchor = anchor,
                        socketTop = socketTop,
                        bulbCenter = bulbCenter,
                        dropPath = dropPath,
                        color = bulbPalette[i % bulbPalette.size],
                        phase = i * 0.85f,
                        isCenterStar = i == bulbCount / 2
                    )
                }

                val boughStroke = Stroke(width = 5.5f * d, cap = StrokeCap.Round)
                val wireStroke = Stroke(width = 1.1f * d, cap = StrokeCap.Round)
                val socketSize = Size(3.8f * d, 2.8f * d)
                val socketRadius = CornerRadius(1.0f * d, 1.0f * d)

                onDrawBehind {
                    val tSec = elapsedMs.longValue / 1000f

                    drawPath(path = boughPath, color = spruceDark.copy(alpha = 0.90f), style = boughStroke)

                    for (s in sprigs) {
                        drawLine(
                            color = (if (s.isLight) spruceLight else spruceDark).copy(alpha = 0.92f),
                            start = s.start,
                            end = s.lowerEnd,
                            strokeWidth = 1.6f * d,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = spruceLight.copy(alpha = 0.72f),
                            start = s.start,
                            end = s.sideEnd,
                            strokeWidth = 1.3f * d,
                            cap = StrokeCap.Round
                        )
                        s.snowCenter?.let { sc ->
                            drawCircle(color = snowFleck.copy(alpha = 0.78f), radius = 1.5f * d, center = sc)
                        }
                    }

                    drawPath(path = wirePath, color = wireColor.copy(alpha = 0.50f), style = wireStroke)

                    for (b in bulbs) {
                        val breathe = 0.76f + 0.24f * sin(tSec * 2.1f + b.phase).toFloat()
                        val haloAlpha = (0.30f * breathe).coerceIn(0.12f, 0.38f)

                        drawLine(
                            color = wireColor.copy(alpha = 0.58f),
                            start = b.anchor,
                            end = b.socketTop,
                            strokeWidth = 0.9f * d
                        )

                        // Dual concentric soft circles — zero radialGradient shader alloc per frame!
                        drawCircle(
                            color = b.color.copy(alpha = haloAlpha * 0.42f),
                            radius = 12.0f * d * (0.94f + 0.08f * breathe),
                            center = b.bulbCenter
                        )
                        drawCircle(
                            color = b.color.copy(alpha = haloAlpha * 0.78f),
                            radius = 6.8f * d,
                            center = b.bulbCenter
                        )

                        drawRoundRect(
                            color = goldSocket,
                            topLeft = Offset(b.anchor.x - 1.9f * d, b.socketTop.y - 0.5f * d),
                            size = socketSize,
                            cornerRadius = socketRadius
                        )

                        drawPath(
                            path = b.dropPath,
                            color = b.color.copy(alpha = (0.85f + 0.15f * breathe).coerceIn(0.75f, 1f))
                        )

                        drawCircle(
                            color = Color.White.copy(alpha = 0.50f * breathe),
                            radius = 1.3f * d,
                            center = Offset(b.anchor.x, b.bulbCenter.y + 0.3f * d)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = 0.75f * d,
                            center = Offset(b.anchor.x - 1.05f * d, b.bulbCenter.y - 1.1f * d)
                        )

                        if (b.isCenterStar) {
                            val starR = 5.2f * d * breathe
                            for (a in 0 until 4) {
                                val ang = a * (PI / 2.0)
                                drawLine(
                                    color = Color.White.copy(alpha = 0.38f * breathe),
                                    start = b.bulbCenter,
                                    end = Offset(
                                        b.bulbCenter.x + (cos(ang) * starR).toFloat(),
                                        b.bulbCenter.y + (sin(ang) * starR).toFloat()
                                    ),
                                    strokeWidth = 0.9f * d,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
    )
}
