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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.PlaylistEntity
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.ui.components.AlbumArtThumb
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.components.TrackRow
import xyz.x91m0n.oxsong.ui.components.formatDurationHours
import xyz.x91m0n.oxsong.ui.components.formatTrackCount
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

@Composable
fun PlaylistCoverMosaic(
    tracks: List<TrackEntity>,
    cornerRadius: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val pal = LocalOxPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val uniqueCovers = remember(tracks) {
        tracks.distinctBy { it.albumId }.take(4)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(pal.surfaceElevated)
            .border(1.dp, pal.hairline, shape),
        contentAlignment = Alignment.Center
    ) {
        when {
            uniqueCovers.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AlbumArtThumb(
                            uri = uniqueCovers[0].albumArtUri,
                            contentUri = uniqueCovers[0].contentUri,
                            trackId = uniqueCovers[0].id,
                            size = 96.dp,
                            cornerRadius = 0.dp,
                            sizePx = 160,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        AlbumArtThumb(
                            uri = uniqueCovers[1].albumArtUri,
                            contentUri = uniqueCovers[1].contentUri,
                            trackId = uniqueCovers[1].id,
                            size = 96.dp,
                            cornerRadius = 0.dp,
                            sizePx = 160,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AlbumArtThumb(
                            uri = uniqueCovers[2].albumArtUri,
                            contentUri = uniqueCovers[2].contentUri,
                            trackId = uniqueCovers[2].id,
                            size = 96.dp,
                            cornerRadius = 0.dp,
                            sizePx = 160,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        AlbumArtThumb(
                            uri = uniqueCovers[3].albumArtUri,
                            contentUri = uniqueCovers[3].contentUri,
                            trackId = uniqueCovers[3].id,
                            size = 96.dp,
                            cornerRadius = 0.dp,
                            sizePx = 160,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
            uniqueCovers.isNotEmpty() -> {
                val single = uniqueCovers.first()
                AlbumArtThumb(
                    uri = single.albumArtUri,
                    contentUri = single.contentUri,
                    trackId = single.id,
                    size = 180.dp,
                    cornerRadius = 0.dp,
                    sizePx = 360,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = pal.textMuted.copy(alpha = 0.55f),
                    modifier = Modifier.size(48.dp)
                )
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity,
    playlistTracks: List<TrackEntity>,
    libraryTracks: List<TrackEntity>,
    currentTrackId: Long?,
    onBack: () -> Unit,
    onPlayTrack: (List<TrackEntity>, TrackEntity) -> Unit,
    onShuffleTracks: (List<TrackEntity>) -> Unit,
    onAddAllToFavorites: () -> Unit,
    onSharePlaylistOverWifi: () -> Unit = {},
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onAddTracksToPlaylist: (List<Long>) -> Unit,
    onRemoveTrackFromPlaylist: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onToggleShuffleExclude: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onShowInspector: (TrackEntity) -> Unit
) {
    val pal = LocalOxPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(playlist.name) { mutableStateOf(playlist.name) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddTracksDialog by remember { mutableStateOf(false) }

    val totalMs = remember(playlistTracks) { playlistTracks.sumOf { it.durationMs } }
    val flacCount = remember(playlistTracks) { playlistTracks.count { it.isLossless } }
    val allLiked = remember(playlistTracks) {
        playlistTracks.isNotEmpty() && playlistTracks.all { it.isFavorite }
    }
    val displayed = remember(playlistTracks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) playlistTracks
        else playlistTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = pal.textPrimary
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showAddTracksDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Добавить треки",
                    tint = pal.textPrimary
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Действия",
                        tint = pal.textPrimary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(pal.surfaceElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text("Переименовать", color = pal.textPrimary) },
                        onClick = {
                            menuExpanded = false
                            renameDraft = playlist.name
                            showRenameDialog = true
                        }
                    )
                    if (playlistTracks.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Отправить по Wi-Fi", color = pal.textPrimary) },
                            onClick = {
                                menuExpanded = false
                                onSharePlaylistOverWifi()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Добавить все в «Нравится»", color = pal.textPrimary) },
                            onClick = {
                                menuExpanded = false
                                onAddAllToFavorites()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Удалить плейлист", color = pal.danger) },
                        onClick = {
                            menuExpanded = false
                            showDeleteConfirm = true
                        }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlaylistCoverMosaic(
                        tracks = playlistTracks,
                        cornerRadius = 22.dp,
                        modifier = Modifier.size(184.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = pal.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        append(formatTrackCount(playlistTracks.size))
                        append(" · ")
                        append(formatDurationHours(totalMs))
                        if (flacCount > 0) {
                            append(" · ")
                            append("$flacCount FLAC")
                        }
                    }
                    Text(
                        text = meta,
                        fontFamily = OxMonoFont,
                        fontSize = 12.sp,
                        color = pal.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TactileBox(
                                onClick = { if (displayed.isNotEmpty()) onShuffleTracks(displayed) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(pal.surface)
                                    .border(1.dp, pal.hairline, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shuffle,
                                    contentDescription = "Перемешать",
                                    tint = pal.textPrimary
                                )
                            }
                            Text("Перемешать", fontSize = 11.sp, color = pal.textSecondary)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TactileBox(
                                onClick = {
                                    val first = displayed.firstOrNull() ?: return@TactileBox
                                    onPlayTrack(displayed, first)
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(pal.accent)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Слушать",
                                    tint = pal.onAccent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                "Слушать",
                                fontSize = 11.sp,
                                color = pal.textPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TactileBox(
                                onClick = { if (playlistTracks.isNotEmpty()) onAddAllToFavorites() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(pal.surface)
                                    .border(1.dp, pal.hairline, CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (allLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "В «Нравится»",
                                    tint = if (allLiked) pal.danger else pal.textPrimary
                                )
                            }
                            Text("В «Нравится»", fontSize = 11.sp, color = pal.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }

            if (playlistTracks.size >= 12) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Поиск в плейлисте", color = pal.textMuted, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = pal.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            if (playlistTracks.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "В плейлисте пока нет треков",
                            style = MaterialTheme.typography.titleMedium,
                            color = pal.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(pal.accent)
                                .clickable { showAddTracksDialog = true }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Добавить треки",
                                color = pal.onAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else if (displayed.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Ничего не найдено", color = pal.textSecondary)
                    }
                }
            } else {
                items(displayed, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        onClick = { onPlayTrack(displayed, track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onToggleShuffleExclude = { onToggleShuffleExclude(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onRemoveFromPlaylist = { onRemoveTrackFromPlaylist(track) },
                        onShowInspector = { onShowInspector(track) }
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = pal.surfaceElevated,
            titleContentColor = pal.textPrimary,
            title = { Text("Переименовать плейлист") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Название") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = renameDraft.trim()
                    if (trimmed.isNotEmpty()) {
                        onRenamePlaylist(trimmed)
                        showRenameDialog = false
                    }
                }) { Text("Сохранить", color = pal.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Отмена", color = pal.textSecondary)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = pal.surfaceElevated,
            titleContentColor = pal.textPrimary,
            textContentColor = pal.textSecondary,
            title = { Text("Удалить «${playlist.name}»?") },
            text = { Text("Файлы на телефоне останутся нетронутыми.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeletePlaylist()
                }) { Text("Удалить", color = pal.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Отмена", color = pal.textSecondary)
                }
            }
        )
    }

    if (showAddTracksDialog) {
        val existingIds = remember(playlistTracks) { playlistTracks.map { it.id }.toHashSet() }
        val candidates = remember(libraryTracks, existingIds) {
            libraryTracks.filterNot { it.id in existingIds }
        }
        var pickerQuery by remember { mutableStateOf("") }
        val selectedIds = remember { mutableStateListOf<Long>() }
        val filteredCandidates = remember(candidates, pickerQuery) {
            val q = pickerQuery.trim().lowercase()
            if (q.isEmpty()) candidates
            else candidates.filter {
                it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
            }
        }

        AlertDialog(
            onDismissRequest = { showAddTracksDialog = false },
            containerColor = pal.surfaceElevated,
            titleContentColor = pal.textPrimary,
            title = { Text("Добавить треки") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("Поиск", color = pal.textMuted, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredCandidates.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Нет доступных треков", color = pal.textSecondary, fontSize = 13.sp)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(filteredCandidates, key = { it.id }) { t ->
                                val isSelected = t.id in selectedIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (isSelected) selectedIds.remove(t.id)
                                            else selectedIds.add(t.id)
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtThumb(
                                        uri = t.albumArtUri,
                                        contentUri = t.contentUri,
                                        trackId = t.id,
                                        size = 38.dp,
                                        cornerRadius = 8.dp,
                                        sizePx = 120
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = t.title,
                                            color = pal.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = t.artist,
                                            color = pal.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) pal.accent else pal.surface)
                                            .border(
                                                1.dp,
                                                if (isSelected) pal.accent else pal.hairline,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = pal.onAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedIds.isNotEmpty()) {
                            onAddTracksToPlaylist(selectedIds.toList())
                        }
                        showAddTracksDialog = false
                    }
                ) {
                    Text(
                        if (selectedIds.isEmpty()) "Готово" else "Добавить (${selectedIds.size})",
                        color = pal.accent
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTracksDialog = false }) {
                    Text("Отмена", color = pal.textSecondary)
                }
            }
        )
    }
}
