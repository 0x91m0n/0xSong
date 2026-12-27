package xyz.x91m0n.oxsong.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.toArgb
import xyz.x91m0n.oxsong.domain.mixes.YearReviewReport
import xyz.x91m0n.oxsong.ui.theme.OxThemePalette
import java.io.IOException

object YearReviewPosterExporter {

    private val WEEKDAYS_RU = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    fun savePosterToGallery(
        context: Context,
        report: YearReviewReport,
        palette: OxThemePalette
    ): Result<String> = runCatching {
        val bitmap = renderPoster(report, palette)
        val fileName = "0xSong_Itogi_${report.year}_${System.currentTimeMillis() % 100_000}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/0xSong")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Не удалось создать файл в Галерее")

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IOException("Ошибка записи PNG")
                }
            } ?: throw IOException("Не удалось открыть поток записи")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        } finally {
            bitmap.recycle()
        }

        "Pictures/0xSong/$fileName"
    }

    private fun renderPoster(report: YearReviewReport, palette: OxThemePalette): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgInt = palette.background.toArgb()
        val surfInt = palette.surface.toArgb()
        val accentInt = palette.accent.toArgb()
        val secInt = palette.secondary.toArgb()
        val textPri = palette.textPrimary.toArgb()
        val textSec = palette.textSecondary.toArgb()

        // Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(secInt.withAlpha(70, bgInt), bgInt, accentInt.withAlpha(50, bgInt)),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        val sansBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val sansNormal = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            textSize = 34f
            typeface = monoBold
            letterSpacing = 0.08f
        }
        canvas.drawText("0xSONG · ИТОГИ ${report.year}", 84f, 150f, labelPaint)

        val personaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPri
            textSize = 86f
            typeface = sansBold
        }
        canvas.drawText(report.personaTitle, 84f, 270f, personaPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSec
            textSize = 36f
            typeface = sansNormal
        }
        drawWrappedText(canvas, report.personaSubtitle, 84f, 340f, 912f, 48f, subPaint)

        // Hero KPI cards (2x2)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfInt }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSec
            alpha = 65
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            textSize = 54f
            typeface = monoBold
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSec
            textSize = 30f
            typeface = sansNormal
        }

        val kpis = listOf(
            formatDurationHours(report.totalListeningMs) to "время прослушивания",
            "${report.losslessPercent}%" to "доля Lossless (${report.losslessCount} тр.)",
            "${report.uniqueArtists}" to "разных исполнителей",
            "${report.overallSkipRatePercent}%" to "общий процент скипов"
        )
        val gap = 28f
        val cardW = (width - 168f - gap) / 2f
        val cardH = 190f
        kpis.forEachIndexed { idx, (value, label) ->
            val col = idx % 2
            val row = idx / 2
            val left = 84f + col * (cardW + gap)
            val top = 470f + row * (cardH + gap)
            val rect = RectF(left, top, left + cardW, top + cardH)
            canvas.drawRoundRect(rect, 32f, 32f, cardPaint)
            canvas.drawRoundRect(rect, 32f, 32f, strokePaint)
            canvas.drawText(value, left + 34f, top + 96f, kpiValuePaint)
            canvas.drawText(label, left + 34f, top + 148f, kpiLabelPaint)
        }

        // Top Artists section
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPri
            textSize = 42f
            typeface = sansBold
        }
        val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPri
            textSize = 36f
            typeface = sansNormal
        }
        val rowMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSec
            textSize = 30f
            typeface = monoBold
            textAlign = Paint.Align.RIGHT
        }

        var y = 970f
        canvas.drawText("Топ исполнителей", 84f, y, sectionPaint)
        y += 66f
        report.topArtists.take(5).forEachIndexed { idx, artist ->
            canvas.drawText("${idx + 1}. ${artist.artist.take(28)}", 84f, y, rowTextPaint)
            canvas.drawText("${artist.playCount} пр.", width - 84f, y, rowMetaPaint)
            y += 62f
        }

        // Top Tracks section
        y += 40f
        canvas.drawText("Топ треков", 84f, y, sectionPaint)
        y += 66f
        report.topTracks.take(5).forEachIndexed { idx, t ->
            canvas.drawText("${idx + 1}. ${t.title.take(26)}", 84f, y, rowTextPaint)
            canvas.drawText("${t.playCount} пр.", width - 84f, y, rowMetaPaint)
            y += 62f
        }

        // Peak rhythm footer
        val footerRect = RectF(84f, 1660f, width - 84f, 1815f)
        canvas.drawRoundRect(footerRect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(footerRect, 28f, 28f, strokePaint)
        val peakDay = WEEKDAYS_RU.getOrElse(report.peakWeekdayIndex) { "Пт" }
        val peakText = "Пик: ${"%02d:00".format(report.peakHour)} · $peakDay · Серия ${report.listeningStreakDays} дн."
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPri
            textSize = 32f
            typeface = monoBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(peakText, width / 2f, 1732f, footerPaint)
        val brandFootPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            textSize = 26f
            typeface = monoBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${report.totalTracks} треков · ${formatBytes(report.totalSizeBytes)} · локальная коллекция", width / 2f, 1782f, brandFootPaint)

        return bitmap
    }

    private fun Int.withAlpha(alpha: Int, base: Int): Int {
        val r = ((this shr 16 and 0xFF) * alpha + (base shr 16 and 0xFF) * (255 - alpha)) / 255
        val g = ((this shr 8 and 0xFF) * alpha + (base shr 8 and 0xFF) * (255 - alpha)) / 255
        val b = ((this and 0xFF) * alpha + (base and 0xFF) * (255 - alpha)) / 255
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ) {
        val words = text.split(" ")
        var line = ""
        var y = startY
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line, x, y, paint)
                line = word
                y += lineHeight
            } else {
                line = test
            }
        }
        if (line.isNotEmpty()) canvas.drawText(line, x, y, paint)
    }
}
