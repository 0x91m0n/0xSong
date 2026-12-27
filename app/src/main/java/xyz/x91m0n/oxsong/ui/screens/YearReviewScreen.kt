package xyz.x91m0n.oxsong.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xyz.x91m0n.oxsong.domain.mixes.YearReviewReport
import xyz.x91m0n.oxsong.ui.components.AlbumArtThumb
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.components.YearReviewPosterExporter
import xyz.x91m0n.oxsong.ui.components.formatBytes
import xyz.x91m0n.oxsong.ui.components.formatDurationHours
import xyz.x91m0n.oxsong.ui.components.formatTimeMs
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

private val WEEKDAY_SHORT = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private const val SLIDE_COUNT = 6

@Composable
fun YearReviewScreen(
    report: YearReviewReport,
    onClose: () -> Unit
) {
    val pal = LocalOxPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var slideIndex by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(1) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var exporting by remember { mutableStateOf(false) }

    fun goNext() {
        if (slideIndex < SLIDE_COUNT - 1) {
            direction = 1
            slideIndex++
        }
    }

    fun goPrev() {
        if (slideIndex > 0) {
            direction = -1
            slideIndex--
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
            .background(
                Brush.verticalGradient(
                    listOf(
                        pal.secondary.copy(alpha = if (pal.isLight) 0.16f else 0.30f),
                        pal.background,
                        pal.accent.copy(alpha = if (pal.isLight) 0.12f else 0.18f)
                    )
                )
            )
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, d -> dragX += d },
                    onDragEnd = {
                        if (dragX < -70f) goNext()
                        else if (dragX > 70f) goPrev()
                        dragX = 0f
                    }
                )
            }
            .pointerInput(slideIndex) {
                detectTapGestures { offset ->
                    // Let bottom button handle taps on last slide
                    if (slideIndex == SLIDE_COUNT - 1 && offset.y > size.height * 0.72f) return@detectTapGestures
                    if (offset.x < size.width * 0.35f) goPrev()
                    else goNext()
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Segmented Story Progress Bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                repeat(SLIDE_COUNT) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (idx <= slideIndex) pal.accent else pal.textMuted.copy(alpha = 0.28f))
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Итоги года ${report.year} · ${slideIndex + 1}/$SLIDE_COUNT",
                    fontFamily = OxMonoFont,
                    fontSize = 11.sp,
                    color = pal.textSecondary
                )
                TactileBox(
                    onClick = onClose,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(pal.surface.copy(alpha = 0.7f))
                        .border(1.dp, pal.hairline, CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = pal.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            AnimatedContent(
                targetState = slideIndex,
                transitionSpec = {
                    (slideInHorizontally(tween(240)) { w -> if (direction > 0) w / 3 else -w / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(180)) { w -> if (direction > 0) -w / 3 else w / 3 } + fadeOut(tween(160)))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "storySlide"
            ) { idx ->
                when (idx) {
                    0 -> IntroPersonaSlide(report)
                    1 -> TopArtistsSlide(report)
                    2 -> TopTracksSlide(report)
                    3 -> FlacDnaSlide(report)
                    4 -> RhythmChartsSlide(report)
                    else -> ExportPosterSlide(
                        report = report,
                        exporting = exporting,
                        onExport = {
                            if (!exporting) {
                                exporting = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        YearReviewPosterExporter.savePosterToGallery(context, report, pal)
                                    }
                                    exporting = false
                                    result.onSuccess { path ->
                                        Toast.makeText(context, "Сохранено: $path", Toast.LENGTH_LONG).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Ошибка: ${err.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (slideIndex < SLIDE_COUNT - 1) "Нажмите справа или смахните влево →" else "0xSong · локальная аналитика без облака",
                fontSize = 11.sp,
                color = pal.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun IntroPersonaSlide(report: YearReviewReport) {
    val pal = LocalOxPalette.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "ВАШ МУЗЫКАЛЬНЫЙ ПРОФИЛЬ",
            fontFamily = OxMonoFont,
            fontSize = 11.sp,
            color = pal.accent
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = report.personaTitle,
            fontSize = 36.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Bold,
            color = pal.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = report.personaSubtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = pal.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Spacer(Modifier.height(34.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StoryMiniStat(formatDurationHours(report.totalListeningMs), "прослушано", Modifier.weight(1f))
            StoryMiniStat("${report.totalTracks}", "треков", Modifier.weight(1f))
            StoryMiniStat("${report.uniqueArtists}", "артистов", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StoryMiniStat("${report.favoritesCount}", "в избранном", Modifier.weight(1f))
            StoryMiniStat("${report.listeningStreakDays} дн.", "серия подряд", Modifier.weight(1f))
            StoryMiniStat(formatTimeMs(report.avgTrackDurationMs), "ср. длина", Modifier.weight(1f))
        }
    }
}

@Composable
private fun TopArtistsSlide(report: YearReviewReport) {
    val pal = LocalOxPalette.current
    val maxPlays = (report.topArtists.maxOfOrNull { it.playCount } ?: 1).coerceAtLeast(1)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center
    ) {
        Text("ТОП ИСПОЛНИТЕЛЕЙ", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.accent)
        Spacer(Modifier.height(8.dp))
        val first = report.topArtists.firstOrNull()
        Text(
            text = first?.artist ?: "Пока мало данных",
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            color = pal.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (first != null) {
            Text(
                text = "${first.playCount} прослушиваний · ${first.trackCount} треков в коллекции",
                style = MaterialTheme.typography.bodyMedium,
                color = pal.textSecondary
            )
        }
        Spacer(Modifier.height(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            report.topArtists.forEachIndexed { idx, artist ->
                val ratio = if (artist.playCount > 0) (artist.playCount.toFloat() / maxPlays.toFloat()).coerceIn(0.08f, 1f)
                else 0.12f
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${idx + 1}. ${artist.artist}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${artist.playCount} пр.",
                            fontFamily = OxMonoFont,
                            fontSize = 11.sp,
                            color = pal.textSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (idx == 0) pal.accent else pal.secondary.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopTracksSlide(report: YearReviewReport) {
    val pal = LocalOxPalette.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center
    ) {
        Text("ТОП 5 ТРЕКОВ", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.accent)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Звучали чаще всего",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = pal.textPrimary
        )
        Spacer(Modifier.height(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            report.topTracks.forEachIndexed { idx, track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(pal.surface.copy(alpha = 0.85f))
                        .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${idx + 1}",
                        fontFamily = OxMonoFont,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (idx == 0) pal.accent else pal.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    AlbumArtThumb(
                        uri = track.albumArtUri,
                        contentUri = track.contentUri,
                        trackId = track.id,
                        size = 48.dp,
                        cornerRadius = 10.dp,
                        sizePx = 160
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${track.playCount}×",
                        fontFamily = OxMonoFont,
                        fontSize = 12.sp,
                        color = pal.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun FlacDnaSlide(report: YearReviewReport) {
    val pal = LocalOxPalette.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("FLAC И КАЧЕСТВО ЗВУКА", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.accent)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "${report.losslessPercent}%",
            fontFamily = OxMonoFont,
            fontSize = 68.sp,
            fontWeight = FontWeight.Bold,
            color = pal.accent
        )
        Text(
            text = "вашей медиатеки — без потерь",
            style = MaterialTheme.typography.titleMedium,
            color = pal.textPrimary
        )
        Spacer(Modifier.height(28.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoryMiniStat("${report.losslessCount}", "FLAC / ALAC", Modifier.weight(1f))
            StoryMiniStat(formatBytes(report.losslessSizeBytes), "объём lossless", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoryMiniStat("${report.avgBitrateKbps} kb/s", "ср. битрейт", Modifier.weight(1f))
            val maxKhz = if (report.maxSampleRateHz > 0) "${report.maxSampleRateHz / 1000} kHz" else "—"
            val maxBit = if (report.maxBitDepth > 0) "${report.maxBitDepth}-bit" else ""
            StoryMiniStat(listOf(maxKhz, maxBit).filter { it.isNotBlank() }.joinToString(" / "), "максимум", Modifier.weight(1f))
        }
    }
}

@Composable
private fun RhythmChartsSlide(report: YearReviewReport) {
    val pal = LocalOxPalette.current
    val peakDay = WEEKDAY_SHORT.getOrElse(report.peakWeekdayIndex) { "Пт" }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center
    ) {
        Text("РИТМ ПРОСЛУШИВАНИЙ", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.accent)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Пик: ${"%02d:00".format(report.peakHour)} · $peakDay",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = pal.textPrimary
        )
        Text(
            text = "Общий процент пропусков: ${report.overallSkipRatePercent}% (${report.totalPlays} досл. / ${report.totalSkips} скипов)",
            style = MaterialTheme.typography.bodySmall,
            color = pal.textSecondary
        )
        Spacer(Modifier.height(24.dp))

        Text("Активность по часам (00–23)", style = MaterialTheme.typography.labelLarge, color = pal.textPrimary)
        Spacer(Modifier.height(8.dp))
        DistributionBarChart(
            values = report.hourlyDistribution,
            peakIndex = report.peakHour,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(pal.surface)
                .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 14.dp)
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "23").forEach { h ->
                Text(h, fontFamily = OxMonoFont, fontSize = 10.sp, color = pal.textMuted)
            }
        }

        Spacer(Modifier.height(24.dp))
        Text("По дням недели", style = MaterialTheme.typography.labelLarge, color = pal.textPrimary)
        Spacer(Modifier.height(8.dp))
        DistributionBarChart(
            values = report.weekdayDistribution,
            peakIndex = report.peakWeekdayIndex,
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(pal.surface)
                .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 14.dp)
        )
        Row(modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            WEEKDAY_SHORT.forEachIndexed { idx, d ->
                Text(
                    text = d,
                    fontFamily = OxMonoFont,
                    fontSize = 10.sp,
                    color = if (idx == report.peakWeekdayIndex) pal.accent else pal.textMuted
                )
            }
        }
    }
}

@Composable
private fun ExportPosterSlide(
    report: YearReviewReport,
    exporting: Boolean,
    onExport: () -> Unit
) {
    val pal = LocalOxPalette.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(pal.surface)
                .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("0xSONG · ${report.year}", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.accent)
            Text(
                text = report.personaTitle,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = pal.textPrimary
            )
            Text(report.personaSubtitle, style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StoryMiniStat(formatDurationHours(report.totalListeningMs), "время", Modifier.weight(1f))
                StoryMiniStat("${report.losslessPercent}%", "FLAC", Modifier.weight(1f))
                StoryMiniStat("${report.overallSkipRatePercent}%", "скипы", Modifier.weight(1f))
            }
            if (report.topArtists.isNotEmpty()) {
                Text(
                    text = "Топ-1: ${report.topArtists.first().artist}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = pal.textPrimary
                )
            }
            if (report.topTracks.isNotEmpty()) {
                Text(
                    text = "Трек года: ${report.topTracks.first().title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(pal.accent)
                .clickable(enabled = !exporting, onClick = onExport),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Download, contentDescription = null, tint = pal.onAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            Text(
                text = if (exporting) "Сохраняем 1080×1920…" else "Сохранить картинкой в Галерею",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = pal.onAccent
            )
        }
    }
}

@Composable
private fun StoryMiniStat(value: String, label: String, modifier: Modifier = Modifier) {
    val pal = LocalOxPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(pal.surface.copy(alpha = 0.85f))
            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontFamily = OxMonoFont,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = pal.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = pal.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DistributionBarChart(
    values: List<Int>,
    peakIndex: Int,
    modifier: Modifier = Modifier
) {
    val pal = LocalOxPalette.current
    val maxVal = (values.maxOrNull() ?: 1).coerceAtLeast(1)
    Canvas(modifier = modifier) {
        val count = values.size.coerceAtLeast(1)
        val gap = if (count > 10) 4.dp.toPx() else 10.dp.toPx()
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        values.forEachIndexed { idx, v ->
            val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(if (v == 0) 0.06f else 0.14f, 1f)
            val barH = size.height * ratio
            val x = idx * (barW + gap)
            val y = size.height - barH
            drawRoundRect(
                color = if (idx == peakIndex && v > 0) pal.accent else pal.secondary.copy(alpha = if (v == 0) 0.22f else 0.65f),
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }
}
