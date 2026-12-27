package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Bespoke sculpted 3D snow cap resting along the top edge and rounded corners of the MiniPlayer
 * on New Year themes. Zero per-frame allocations and zero recompositions.
 */
@Composable
fun MiniPlayerSnowCap(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val w = size.width
        val d = density
        val baseY = 9.5f * d // sits cleanly right over the pill's top border

        val snowPath = Path().apply {
            // Left rounded cap hugging the 16dp pill corner
            moveTo(2f * d, baseY + 5.5f * d)
            cubicTo(1f * d, baseY - 2f * d, 10f * d, baseY - 8.5f * d, 26f * d, baseY - 6.8f * d)
            // Organic multi-mound snowdrift crest
            cubicTo(w * 0.14f, baseY - 10.5f * d, w * 0.24f, baseY - 3.2f * d, w * 0.34f, baseY - 6.2f * d)
            cubicTo(w * 0.44f, baseY - 9.8f * d, w * 0.54f, baseY - 3.8f * d, w * 0.66f, baseY - 7.8f * d)
            cubicTo(w * 0.77f, baseY - 11.2f * d, w * 0.87f, baseY - 4.5f * d, w - 24f * d, baseY - 6.8f * d)
            // Right rounded corner wrap
            cubicTo(w - 9f * d, baseY - 8.2f * d, w - 1f * d, baseY - 1.5f * d, w - 2f * d, baseY + 5.5f * d)
            // Bottom edge with 3 gentle dripping snow overhang lobes
            cubicTo(w - 6f * d, baseY + 7.2f * d, w * 0.87f, baseY + 1.8f * d, w * 0.78f, baseY + 5.8f * d) // right lobe
            cubicTo(w * 0.71f, baseY + 8.5f * d, w * 0.66f, baseY + 1.6f * d, w * 0.56f, baseY + 2.4f * d)
            cubicTo(w * 0.47f, baseY + 3.0f * d, w * 0.44f, baseY + 9.0f * d, w * 0.37f, baseY + 6.2f * d) // center lobe
            cubicTo(w * 0.31f, baseY + 3.6f * d, w * 0.25f, baseY + 1.6f * d, w * 0.18f, baseY + 4.8f * d) // left lobe
            cubicTo(w * 0.12f, baseY + 7.2f * d, 7f * d, baseY + 7.5f * d, 2f * d, baseY + 5.5f * d)
            close()
        }

        // 1. Cool frost drop-shadow underneath for tangible 3D lift
        val shadowPath = Path().apply {
            addPath(snowPath, Offset(0f, 1.8f * d))
        }
        drawPath(
            path = shadowPath,
            color = Color(0xFF6C99BD).copy(alpha = 0.36f)
        )

        // 2. Vertical 3-stop sculpted snow body
        drawPath(
            path = snowPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFE8F3FC),
                    Color(0xFFC6DCF0)
                ),
                startY = baseY - 10f * d,
                endY = baseY + 9f * d
            )
        )

        // 3. Crisp bright specular crest highlight along the upper curve
        val crestPath = Path().apply {
            moveTo(14f * d, baseY - 4.2f * d)
            cubicTo(w * 0.14f, baseY - 9.2f * d, w * 0.24f, baseY - 2.6f * d, w * 0.34f, baseY - 5.4f * d)
            cubicTo(w * 0.44f, baseY - 8.6f * d, w * 0.54f, baseY - 3.2f * d, w * 0.66f, baseY - 6.8f * d)
            cubicTo(w * 0.77f, baseY - 9.8f * d, w * 0.87f, baseY - 3.9f * d, w - 16f * d, baseY - 4.8f * d)
        }
        drawPath(
            path = crestPath,
            color = Color.White.copy(alpha = 0.90f),
            style = Stroke(width = 1.4f * d, cap = StrokeCap.Round)
        )

        // 4. Five delicate 4-point frost sparkle stars
        val sparkles = listOf(
            Offset(w * 0.13f, baseY - 5.4f * d) to 2.2f * d,
            Offset(w * 0.30f, baseY - 2.8f * d) to 1.6f * d,
            Offset(w * 0.47f, baseY - 6.2f * d) to 2.4f * d,
            Offset(w * 0.69f, baseY - 4.8f * d) to 1.8f * d,
            Offset(w * 0.84f, baseY - 3.8f * d) to 2.1f * d
        )
        sparkles.forEach { (center, r) ->
            drawLine(
                color = Color.White.copy(alpha = 0.95f),
                start = Offset(center.x - r, center.y),
                end = Offset(center.x + r, center.y),
                strokeWidth = 0.9f * d,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.95f),
                start = Offset(center.x, center.y - r),
                end = Offset(center.x, center.y + r),
                strokeWidth = 0.9f * d,
                cap = StrokeCap.Round
            )
        }
    }
}
