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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import xyz.x91m0n.oxsong.data.db.PlaylistEntity
import xyz.x91m0n.oxsong.data.db.PlaylistTrackCrossRef
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.artists.ArtistParser
import xyz.x91m0n.oxsong.playback.QueueItemUi
import xyz.x91m0n.oxsong.ui.components.AlbumArtThumb
import xyz.x91m0n.oxsong.ui.components.TrackRow
import xyz.x91m0n.oxsong.ui.components.formatDurationHours
import xyz.x91m0n.oxsong.ui.components.formatTrackCount
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette

@Composable
fun AlbumsScreen(
    tracks: List<TrackEntity>,
    folderAlbums: Map<String, List<TrackEntity>> = emptyMap(),
    onPlayAlbum: (List<TrackEntity>, String) -> Unit
) {
    val pal = LocalOxPalette.current
    var showSingles by remember { mutableStateOf(false) }

    val allAlbums = remember(tracks) {
        tracks.groupBy { it.albumId to it.album }
            .entries
            .map { (key, list) -> Triple("${key.first}_${key.second}", key.second, list.sortedBy { it.trackNumber }) }
            .sortedBy { it.second.lowercase() }
    }
    val folderAlbumCards = remember(folderAlbums) {
        folderAlbums.entries.map { (path, list) ->
            val name = path.trimEnd('/').substringAfterLast('/').ifBlank { path }
            Triple("folder_$path", name, list.sortedBy { it.fileName.lowercase() })
        }.sortedBy { it.second.lowercase() }
    }
    val singlesCount = remember(allAlbums) { allAlbums.count { it.third.size < 2 } }
    val albums = remember(allAlbums, folderAlbumCards, showSingles) {
        val regular = if (showSingles) allAlbums else allAlbums.filter { it.third.size >= 2 }
        folderAlbumCards + regular
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Альбомы (${albums.size})",
                style = MaterialTheme.typography.headlineMedium,
                color = pal.textPrimary
            )
            if (singlesCount > 0) {
                Text(
                    text = if (showSingles) "Скрыть синглы" else "+$singlesCount сингл.",
                    fontFamily = OxMonoFont,
                    fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp),
                    color = if (showSingles) pal.accent else pal.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.surface)
                        .border(1.dp, if (showSingles) pal.accent.copy(alpha = 0.5f) else pal.hairline, RoundedCornerShape(8.dp))
                        .clickable { showSingles = !showSingles }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            items(albums, key = { it.first }) { (cardKey, albumName, albumTracks) ->
                val isFolderAlbum = cardKey.startsWith("folder_")
                Column(
                    modifier = Modifier
                        .clickable { onPlayAlbum(albumTracks, albumName) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                    ) {
                        AlbumArtThumb(
                            uri = albumTracks.firstOrNull()?.albumArtUri,
                            contentUri = albumTracks.firstOrNull()?.contentUri,
                            trackId = albumTracks.firstOrNull()?.id,
                            size = 180.dp,
                            cornerRadius = 16.dp,
                            sizePx = 320,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = albumName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = pal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isFolderAlbum) "Папка · ${albumTracks.size} тр."
                        else "${albumTracks.firstOrNull()?.artist.orEmpty()} · ${albumTracks.size} тр.",
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ArtistsScreen(
    tracks: List<TrackEntity>,
    artistPhotos: Map<String, String?>,
    onRequestArtistPhoto: (String) -> Unit,
    onOpenArtist: (String) -> Unit = {},
    onPlayArtist: (List<TrackEntity>, String) -> Unit
) {
    val pal = LocalOxPalette.current
    var searchQuery by remember { mutableStateOf("") }
    val allArtists = remember(tracks) {
        ArtistParser.groupTracksByArtist(tracks)
    }
    val artists = remember(allArtists, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allArtists
        else allArtists.filter { it.displayName.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 156.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                Text(
                    text = "Исполнители",
                    style = MaterialTheme.typography.headlineMedium,
                    color = pal.textPrimary
                )
                Text(
                    text = "${artists.size}",
                    fontFamily = OxMonoFont,
                    fontSize = 13.sp,
                    color = pal.textMuted,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            if (allArtists.size >= 15) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск исполнителя", color = pal.textMuted, fontSize = 13.sp) },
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
                        .padding(bottom = 10.dp)
                )
            }
        }
        items(artists, key = { it.key }) { group ->
            val artist = group.displayName
            val list = group.tracks
            val photoUrl = artistPhotos[group.key] ?: artistPhotos[artist]
            LaunchedEffect(group.key) {
                if (!artistPhotos.containsKey(group.key) && !artistPhotos.containsKey(artist)) {
                    onRequestArtistPhoto(artist)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenArtist(group.key) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(999.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = pal.accent.copy(alpha = 0.7f))
                    if (!photoUrl.isNullOrBlank()) {
                        val ctx = LocalContext.current
                        val req = remember(photoUrl) {
                            ImageRequest.Builder(ctx)
                                .data(photoUrl)
                                .size(144, 144)
                                .allowRgb565(true)
                                .memoryCacheKey("artist_$photoUrl")
                                .diskCacheKey("artist_$photoUrl")
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = artist,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        artist,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = pal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val flacCount = list.count { it.isLossless }
                    val subtitle = buildString {
                        append(formatTrackCount(list.size))
                        if (flacCount > 0) append(" · $flacCount FLAC")
                        if (group.collabTracks.isNotEmpty()) append(" · ${group.collabTracks.size} фит.")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, CircleShape)
                        .clickable { onPlayArtist(list, artist) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Слушать",
                        tint = pal.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    crossRefs: List<PlaylistTrackCrossRef>,
    tracks: List<TrackEntity>,
    onOpenPlaylist: (Long) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onPlayTracks: (List<TrackEntity>, String) -> Unit,
    onOpenImportDialog: () -> Unit = {},
    onImportAutoPlaylists: () -> Unit = {}
) {
    val pal = LocalOxPalette.current
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val trackMap = remember(tracks) { tracks.associateBy { it.id } }
    val playlistTracksMap = remember(crossRefs, trackMap) {
        crossRefs.groupBy { it.playlistId }
            .mapValues { (_, refs) ->
                refs.sortedBy { it.position }.mapNotNull { trackMap[it.trackId] }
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Плейлисты",
                    style = MaterialTheme.typography.headlineMedium,
                    color = pal.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${playlists.size}",
                    fontFamily = OxMonoFont,
                    fontSize = 13.sp,
                    color = pal.textMuted,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenImportDialog)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = "Импорт",
                        tint = pal.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Импорт", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = pal.textPrimary)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.accent)
                        .clickable { showCreate = true }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Создать",
                        tint = pal.onAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Создать", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.onAccent)
                }
            }
        }

        if (playlists.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Пока нет плейлистов",
                    style = MaterialTheme.typography.titleMedium,
                    color = pal.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Создайте свой плейлист или импортируйте из Oto Music.",
                    style = MaterialTheme.typography.bodySmall,
                    color = pal.textSecondary
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.accent)
                            .clickable { showCreate = true }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("Создать плейлист", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.onAccent)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(10.dp))
                            .clickable(onClick = onImportAutoPlaylists)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Импорт из Oto", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.textPrimary)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 132.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(playlists, key = { it.id }) { pl ->
                    val plTracks = playlistTracksMap[pl.id].orEmpty()
                    val totalMs = remember(plTracks) { plTracks.sumOf { it.durationMs } }
                    Column(
                        modifier = Modifier
                            .clickable { onOpenPlaylist(pl.id) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        ) {
                            PlaylistCoverMosaic(
                                tracks = plTracks,
                                cornerRadius = 16.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (plTracks.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(pal.surfaceElevated.copy(alpha = 0.90f))
                                        .border(1.dp, pal.hairline, CircleShape)
                                        .clickable { onPlayTracks(plTracks, pl.name) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Слушать",
                                        tint = pal.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = pl.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (plTracks.isEmpty()) "Пустой плейлист"
                            else "${formatTrackCount(plTracks.size)} · ${formatDurationHours(totalMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = pal.surfaceElevated,
            titleContentColor = pal.textPrimary,
            title = { Text("Новый плейлист") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Название") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        onCreatePlaylist(newName.trim())
                        newName = ""
                        showCreate = false
                    }
                }) { Text("Создать", color = pal.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Отмена", color = pal.textSecondary) }
            }
        )
    }
}

@Composable
fun FoldersScreen(
    tracks: List<TrackEntity>,
    onBack: () -> Unit,
    onConfigureFolders: () -> Unit = {},
    onPlayFolder: (List<TrackEntity>, String) -> Unit
) {
    val pal = LocalOxPalette.current
    val folders = remember(tracks) {
        tracks.groupBy { it.folderPath }
            .entries
            .map { (path, list) -> path to list }
            .sortedByDescending { it.second.size }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
            }
            Text(
                text = "Папки (${folders.size})",
                style = MaterialTheme.typography.titleLarge,
                color = pal.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(pal.accent.copy(alpha = 0.14f))
                    .border(1.dp, pal.accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onConfigureFolders)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text("Настроить папки", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.accent)
            }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
            items(folders, key = { it.first }) { (path, list) ->
                val shortName = path.trimEnd('/').substringAfterLast('/').ifBlank { path }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPlayFolder(list, shortName) }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = pal.accent)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            shortName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = pal.textPrimary
                        )
                        Text(
                            text = "${list.size} треков · $path",
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(104.dp)) }
        }
    }
}

@Composable
fun QueueScreen(
    queue: List<QueueItemUi>,
    currentIndex: Int,
    onBack: () -> Unit,
    onJump: (Int) -> Unit,
    onRemove: (Int) -> Unit
) {
    val pal = LocalOxPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
            }
            Text(
                text = "Очередь (${queue.size})",
                style = MaterialTheme.typography.titleLarge,
                color = pal.textPrimary
            )
        }
        if (queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Очередь пуста", color = pal.textSecondary)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 104.dp)) {
                itemsIndexed(queue, key = { idx, item -> "${idx}_${item.track.id}" }) { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            TrackRow(
                                track = item.track,
                                isActive = idx == currentIndex,
                                badgeOverride = item.reason,
                                onClick = { onJump(idx) }
                            )
                        }
                        IconButton(onClick = { onRemove(idx) }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Убрать",
                                tint = pal.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
