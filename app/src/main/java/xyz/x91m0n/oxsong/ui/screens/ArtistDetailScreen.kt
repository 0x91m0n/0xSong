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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.artists.ArtistGroup
import xyz.x91m0n.oxsong.ui.components.AlbumArtThumb
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.components.TrackRow
import xyz.x91m0n.oxsong.ui.components.formatDurationHours
import xyz.x91m0n.oxsong.ui.components.formatTrackCount
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

private enum class ArtistTrackFilter(val label: String) {
    ALL("Все"),
    SOLO("Соло"),
    COLLABS("Фиты"),
    FLAC("Только FLAC")
}

@Composable
fun ArtistDetailScreen(
    group: ArtistGroup,
    artistPhotoUrl: String?,
    currentTrackId: Long?,
    onRequestArtistPhoto: (String) -> Unit,
    onBack: () -> Unit,
    onPlayTrack: (List<TrackEntity>, TrackEntity) -> Unit,
    onShuffleTracks: (List<TrackEntity>) -> Unit,
    onAddAllToFavorites: () -> Unit,
    onShareAllOverWifi: () -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onToggleShuffleExclude: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onShareOverWifi: (TrackEntity) -> Unit,
    onShowInspector: (TrackEntity) -> Unit
) {
    val pal = LocalOxPalette.current
    var filter by remember { mutableStateOf(ArtistTrackFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(group.displayName) {
        if (artistPhotoUrl.isNullOrBlank()) {
            onRequestArtistPhoto(group.displayName)
        }
    }

    val totalMs = remember(group.tracks) { group.tracks.sumOf { it.durationMs } }
    val flacCount = remember(group.tracks) { group.tracks.count { it.isLossless } }
    val allLiked = remember(group.tracks) {
        group.tracks.isNotEmpty() && group.tracks.all { it.isFavorite }
    }

    val availableFilters = remember(group.tracks, group.collabTracks, flacCount) {
        buildList {
            add(ArtistTrackFilter.ALL to "Все (${group.tracks.size})")
            if (group.collabTracks.isNotEmpty()) {
                add(ArtistTrackFilter.SOLO to "Соло (${group.soloTracks.size})")
                add(ArtistTrackFilter.COLLABS to "Фиты (${group.collabTracks.size})")
            }
            if (flacCount in 1 until group.tracks.size) {
                add(ArtistTrackFilter.FLAC to "Только FLAC ($flacCount)")
            }
        }
    }

    val displayed = remember(group, filter, searchQuery) {
        val base = when (filter) {
            ArtistTrackFilter.ALL -> group.tracks
            ArtistTrackFilter.SOLO -> group.soloTracks
            ArtistTrackFilter.COLLABS -> group.collabTracks
            ArtistTrackFilter.FLAC -> group.tracks.filter { it.isLossless }
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) base
        else base.filter {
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
                        text = { Text("Отправить по Wi-Fi", color = pal.textPrimary) },
                        onClick = {
                            menuExpanded = false
                            onShareAllOverWifi()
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
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 156.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(148.dp)
                            .clip(CircleShape)
                            .background(pal.surfaceElevated)
                            .border(1.dp, pal.hairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val fallbackTrack = group.tracks.firstOrNull()
                        if (!artistPhotoUrl.isNullOrBlank()) {
                            val ctx = LocalContext.current
                            val req = remember(artistPhotoUrl) {
                                ImageRequest.Builder(ctx)
                                    .data(artistPhotoUrl)
                                    .size(360, 360)
                                    .allowRgb565(true)
                                    .memoryCacheKey("artist_$artistPhotoUrl")
                                    .diskCacheKey("artist_$artistPhotoUrl")
                                    .build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = group.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (fallbackTrack != null) {
                            AlbumArtThumb(
                                uri = fallbackTrack.albumArtUri,
                                contentUri = fallbackTrack.contentUri,
                                trackId = fallbackTrack.id,
                                size = 148.dp,
                                cornerRadius = 74.dp,
                                sizePx = 360,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = pal.accent.copy(alpha = 0.7f),
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = group.displayName,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = pal.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        append(formatTrackCount(group.tracks.size))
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
                                onClick = { if (group.tracks.isNotEmpty()) onAddAllToFavorites() },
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
                    Spacer(Modifier.height(4.dp))
                }
            }

            if (availableFilters.size > 1) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableFilters, key = { it.first.name }) { (option, label) ->
                            val selected = option == filter
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) pal.accent.copy(alpha = 0.16f) else pal.surface)
                                    .border(
                                        1.dp,
                                        if (selected) pal.accent.copy(alpha = 0.6f) else pal.hairline,
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable { filter = option }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) pal.accent else pal.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (group.tracks.size >= 12) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Поиск у исполнителя", color = pal.textMuted, fontSize = 13.sp) },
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

            if (displayed.isEmpty()) {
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
                        onShareOverWifi = { onShareOverWifi(track) },
                        onShowInspector = { onShowInspector(track) }
                    )
                }
            }
        }
    }
}
