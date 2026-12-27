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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.ShuffleDeckEntryEntity
import xyz.x91m0n.oxsong.data.db.ShuffleDeckMetaEntity
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

@Composable
fun ShuffleLabScreen(
    tracks: List<TrackEntity>,
    activeMode: ShuffleMode,
    deckMeta: ShuffleDeckMetaEntity?,
    deckEntries: List<ShuffleDeckEntryEntity>,
    demoteChronicSkipsInWave: Boolean = false,
    chronicSkipCount: Int = 0,
    onBack: () -> Unit,
    onSelectMode: (ShuffleMode) -> Unit,
    onToggleDemoteChronicSkips: (Boolean) -> Unit = {},
    onReshufflePlay: () -> Unit,
    onRestoreExcluded: (TrackEntity) -> Unit
) {
    val pal = LocalOxPalette.current
    val trackMap = remember(tracks) { tracks.associateBy { it.id } }
    val excludedTracks = remember(tracks) { tracks.filter { it.isExcludedFromShuffle } }
    val cursor = deckMeta?.cursor ?: 0
    val total = deckMeta?.totalSize ?: tracks.size
    val progress = if (total > 0) (cursor.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val upcomingEntries = remember(deckEntries, cursor) {
        if (deckEntries.isEmpty()) emptyList() else deckEntries.drop(cursor).take(30)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
                    }
                    Column {
                        Text("Перемешивание", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                        Text("Как выбирается следующий трек", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.accent)
                        .clickable(onClick = onReshufflePlay)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Перемешать", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.onAccent)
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
                    Text("Сыграно до нового круга", style = MaterialTheme.typography.bodyMedium, color = pal.textPrimary)
                    Text("$cursor / $total", fontFamily = OxMonoFont, fontWeight = FontWeight.SemiBold, color = pal.accent)
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = pal.accent,
                    trackColor = pal.surfaceElevated
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Один артист подряд: ${deckMeta?.consecutiveArtistClumps ?: 0}", fontSize = 12.sp, color = pal.textSecondary)
                    Text("Круг #${deckMeta?.cycleNumber ?: 1}", fontSize = 12.sp, fontFamily = OxMonoFont, color = pal.textMuted)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShuffleMode.entries.forEach { mode ->
                    val selected = mode == activeMode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) pal.surfaceElevated else pal.surface)
                            .border(1.dp, if (selected) pal.accent else pal.hairline, RoundedCornerShape(16.dp))
                            .clickable { onSelectMode(mode) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = mode.titleRu,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) pal.accent else pal.textPrimary
                            )
                            Text(
                                text = mode.subtitleRu,
                                style = MaterialTheme.typography.bodySmall,
                                color = pal.textSecondary
                            )
                        }
                        if (selected) {
                            Text("Выбрано", fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.accent)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Учитывать кладбище скипов",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pal.textPrimary
                    )
                    Text(
                        text = "Мягко сдвигает в хвост волны только хронически скипаемые треки (≤ 15 сек, разные дни, без лайков · сейчас: $chronicSkipCount)",
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Switch(
                    checked = demoteChronicSkipsInWave,
                    onCheckedChange = onToggleDemoteChronicSkips,
                    colors = SwitchDefaults.colors(checkedThumbColor = pal.onAccent, checkedTrackColor = pal.accent)
                )
            }
        }

        item {
            Text("Далее по списку", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
        }

        if (upcomingEntries.isEmpty()) {
            item {
                Text("Нажмите «Перемешать», чтобы составить список.", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
            }
        } else {
            itemsIndexed(upcomingEntries, key = { idx, e -> "${e.position}_${e.trackId}_$idx" }) { _, entry ->
                val track = trackMap[entry.trackId] ?: return@itemsIndexed
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, fontSize = 11.sp, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(entry.reason, fontSize = 10.sp, fontFamily = OxMonoFont, color = pal.textMuted, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        if (excludedTracks.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("Скрыты из перемешивания (${excludedTracks.size})", style = MaterialTheme.typography.titleSmall, color = pal.textPrimary)
            }
            itemsIndexed(excludedTracks, key = { _, t -> "ex_${t.id}" }) { _, track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${track.title} — ${track.artist}", style = MaterialTheme.typography.bodySmall, color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onRestoreExcluded(track) }) { Text("Вернуть", fontSize = 12.sp, color = pal.accent) }
                }
            }
        }
    }
}
