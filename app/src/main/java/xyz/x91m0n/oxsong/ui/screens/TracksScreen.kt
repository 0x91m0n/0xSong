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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.search.SearchMatch
import xyz.x91m0n.oxsong.domain.search.SmartSearchEngine
import xyz.x91m0n.oxsong.ui.components.TrackRow
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

enum class TrackSort(val label: String) {
    DATE_ADDED("Дата добавления"),
    TITLE("Название"),
    ARTIST("Исполнитель"),
    DURATION("Длительность"),
    BITRATE("Битрейт / FLAC")
}

@Composable
fun TracksScreen(
    tracks: List<TrackEntity>,
    currentTrackId: Long?,
    titleOverride: String? = null,
    initialSearch: String = "",
    onOpenDrawer: () -> Unit,
    onPlayTrack: (List<TrackEntity>, TrackEntity) -> Unit,
    onShuffleTracks: (List<TrackEntity>) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onToggleShuffleExclude: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onShareOverWifi: ((TrackEntity) -> Unit)? = null,
    onShowInspector: (TrackEntity) -> Unit
) {
    val pal = LocalOxPalette.current
    var query by remember { mutableStateOf(initialSearch) }
    var sort by remember { mutableStateOf(TrackSort.DATE_ADDED) }
    var ascending by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    var searchResults by remember { mutableStateOf<List<SearchMatch>>(emptyList()) }

    LaunchedEffect(tracks, query, sort, ascending) {
        if (query.isBlank()) {
            val sorted = when (sort) {
                TrackSort.DATE_ADDED -> tracks.sortedBy { it.dateAddedSec }
                TrackSort.TITLE -> tracks.sortedBy { it.title.lowercase() }
                TrackSort.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
                TrackSort.DURATION -> tracks.sortedBy { it.durationMs }
                TrackSort.BITRATE -> tracks.sortedBy { (if (it.isLossless) 10_000_000 else 0) + it.bitrateBps }
            }
            val ordered = if (ascending) sorted else sorted.reversed()
            searchResults = ordered.map { SearchMatch(track = it, score = 0) }
        } else {
            delay(110L)
            searchResults = withContext(Dispatchers.Default) {
                SmartSearchEngine.search(tracks, query)
            }
        }
    }

    val displayed = remember(searchResults) { searchResults.map { it.track } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
    ) {
        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(pal.surface)
                .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenDrawer) {
                Icon(Icons.Default.Menu, contentDescription = "Меню", tint = pal.textPrimary)
            }
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = titleOverride ?: "Поиск по трекам, артистам и тексту песни",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pal.textMuted
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = pal.textPrimary),
                    cursorBrush = SolidColor(pal.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Close, contentDescription = "Очистить", tint = pal.textSecondary)
                }
            }
        }

        // Sort + count + CSPRNG shuffle button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(10.dp))
                        .clickable { sortMenuOpen = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sort.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = pal.textPrimary
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = pal.textSecondary
                    )
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    modifier = Modifier.background(pal.surfaceElevated)
                ) {
                    TrackSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label, color = pal.textPrimary) },
                            onClick = {
                                if (sort == option) ascending = !ascending
                                else {
                                    sort = option
                                    ascending = option == TrackSort.TITLE || option == TrackSort.ARTIST
                                }
                                sortMenuOpen = false
                            }
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${displayed.size} тр.",
                    fontSize = 11.sp,
                    fontFamily = OxMonoFont,
                    color = pal.textMuted
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.accent)
                        .clickable { if (displayed.isNotEmpty()) onShuffleTracks(displayed) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null, tint = pal.onAccent, modifier = Modifier.size(15.dp))
                    Text("Шаффл", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.onAccent)
                }
            }
        }

        if (displayed.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (tracks.isEmpty()) "Треки не найдены.\nПроверьте разрешение или нажмите «Сканировать»." else "Ничего не найдено по запросу «$query»",
                    style = MaterialTheme.typography.bodyMedium,
                    color = pal.textSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 104.dp)
            ) {
                items(searchResults, key = { it.track.id }) { match ->
                    val track = match.track
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        badgeOverride = match.matchBadge,
                        lyricSnippet = match.lyricSnippet,
                        onClick = { onPlayTrack(displayed, track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onToggleShuffleExclude = { onToggleShuffleExclude(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onShareOverWifi = onShareOverWifi?.let { cb -> { cb(track) } },
                        onShowInspector = { onShowInspector(track) }
                    )
                }
            }
        }
    }
}
