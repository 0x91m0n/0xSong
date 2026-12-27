package xyz.x91m0n.oxsong.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.mixes.AudioDnaReport
import xyz.x91m0n.oxsong.domain.mixes.YearReviewReport
import xyz.x91m0n.oxsong.ui.components.formatBytes
import xyz.x91m0n.oxsong.ui.components.formatDurationHours
import xyz.x91m0n.oxsong.ui.components.formatTimeMs
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

private val STATS_WEEKDAYS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
fun StatsScreen(
    dna: AudioDnaReport,
    yearReview: YearReviewReport? = null,
    onBack: () -> Unit,
    onOpenYearReview: () -> Unit = {},
    onForgiveSkips: (TrackEntity) -> Unit = {},
    onExcludeFromShuffle: (TrackEntity) -> Unit
) {
    val pal = LocalOxPalette.current
    val barColors = listOf(pal.accent, pal.secondary, Color(0xFF7FA9C9), Color(0xFFB5A6CC), pal.danger)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
                }
                Column {
                    Text("Audio DNA", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                    Text("Локальная аналитика библиотеки и скипов", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                }
            }
        }

        if (yearReview != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(pal.accent.copy(alpha = 0.22f), pal.secondary.copy(alpha = 0.20f))
                            )
                        )
                        .border(1.dp, pal.accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenYearReview)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = pal.accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Итоги года ${yearReview.year} · Открыть сторис →",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = pal.textPrimary
                        )
                        Text(
                            text = "${yearReview.personaTitle} · 6 слайдов и экспорт постера",
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Качество библиотеки (${dna.totalTracks})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
                    Text(formatBytes(dna.totalSizeBytes), fontSize = 12.sp, fontFamily = OxMonoFont, color = pal.accent)
                }

                if (dna.formatShares.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.surfaceElevated)
                    ) {
                        dna.formatShares.forEachIndexed { idx, share ->
                            Box(
                                modifier = Modifier
                                    .weight(share.count.toFloat().coerceAtLeast(0.01f))
                                    .fillMaxHeight()
                                    .background(barColors[idx % barColors.size])
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        dna.formatShares.take(4).forEachIndexed { idx, share ->
                            Text("● ${share.label} ${share.percent}%", fontSize = 11.sp, fontFamily = OxMonoFont, color = barColors[idx % barColors.size])
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(formatDurationHours(dna.totalListeningMs), "Время", pal.textPrimary, Modifier.weight(1f))
                KpiCard("${dna.listeningStreakDays} дн", "Серия", pal.accent, Modifier.weight(1f))
                KpiCard("${dna.avgBitrateKbps}", "Ср. kb/s", pal.secondary, Modifier.weight(1f))
            }
        }

        if (yearReview != null) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard("${yearReview.uniqueArtists}", "Артистов", pal.textPrimary, Modifier.weight(1f))
                    KpiCard(formatTimeMs(yearReview.avgTrackDurationMs), "Ср. длина", pal.accent, Modifier.weight(1f))
                    KpiCard("${yearReview.overallSkipRatePercent}%", "Скипы", pal.danger, Modifier.weight(1f))
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Ритм дня (пик ${"%02d:00".format(yearReview.peakHour)})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pal.textPrimary
                    )
                    DistributionBarChart(
                        values = yearReview.hourlyDistribution,
                        peakIndex = yearReview.peakHour,
                        modifier = Modifier.fillMaxWidth().height(76.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("00", "06", "12", "18", "23").forEach { h ->
                            Text(h, fontSize = 10.sp, fontFamily = OxMonoFont, color = pal.textMuted)
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Дни недели (пик ${STATS_WEEKDAYS.getOrElse(yearReview.peakWeekdayIndex) { "Пт" }})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pal.textPrimary
                    )
                    DistributionBarChart(
                        values = yearReview.weekdayDistribution,
                        peakIndex = yearReview.peakWeekdayIndex,
                        modifier = Modifier.fillMaxWidth().height(64.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        STATS_WEEKDAYS.forEachIndexed { idx, d ->
                            Text(
                                text = d,
                                fontSize = 10.sp,
                                fontFamily = OxMonoFont,
                                color = if (idx == yearReview.peakWeekdayIndex) pal.accent else pal.textMuted
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.danger.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Кладбище скипов (${dna.skipRadar.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.danger)
                if (dna.skipRadar.isEmpty()) {
                    Text(
                        "Чисто. В хронические попадают только треки (не из «Нравится»), пропущенные ≤ 15 сек минимум 3 раза в разные дни.",
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary
                    )
                } else {
                    dna.skipRadar.forEach { candidate ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.track.title + if (candidate.isChronic) " · хрон." else "",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = if (candidate.isChronic) pal.danger else pal.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val detail = buildString {
                                    if (candidate.earlySkipCount > 0) {
                                        append("Ранних: ${candidate.earlySkipCount} за ${candidate.distinctSkipDays} дн. · в ср. ${formatTimeMs(candidate.avgSkipPositionMs)}")
                                    } else {
                                        append("Скипнут ${candidate.skipRatePercent}% (${candidate.totalAttempts} попыток)")
                                    }
                                }
                                Text(detail, fontSize = 11.sp, color = pal.textSecondary)
                            }
                            Row {
                                TextButton(onClick = { onForgiveSkips(candidate.track) }) {
                                    Text("Простить", fontSize = 11.sp, color = pal.accent)
                                }
                                TextButton(onClick = { onExcludeFromShuffle(candidate.track) }) {
                                    Text("Скрыть", fontSize = 11.sp, color = pal.danger)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (dna.topArtists.isNotEmpty()) {
            item {
                Text("Топ исполнителей", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
            }
            items(dna.topArtists, key = { it.artist }) { stat ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stat.artist, fontWeight = FontWeight.Medium, color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${stat.playCount} просл. · ${stat.trackCount} тр.", fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.textSecondary)
                }
            }
        }
        if (yearReview != null && yearReview.topAlbums.isNotEmpty()) {
            item {
                Text("Топ альбомов", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
            }
            items(yearReview.topAlbums, key = { "${it.album}_${it.artist}" }) { album ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(album.album, fontWeight = FontWeight.Medium, color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(album.artist, fontSize = 11.sp, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${album.playCount} просл. · ${album.trackCount} тр.", fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(value: String, label: String, accent: Color, modifier: Modifier = Modifier) {
    val pal = LocalOxPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(pal.surface)
            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 16.sp, fontFamily = OxMonoFont, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = pal.textSecondary)
    }
}
