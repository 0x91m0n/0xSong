package xyz.x91m0n.oxsong.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.components.TrackRow
import xyz.x91m0n.oxsong.ui.components.formatDurationHours
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

private enum class FavFilter(val label: String) {
    ALL("Всё"),
    FLAC("Только FLAC"),
    RARE("Редко звучали"),
    TOP("Чаще всего")
}

@Composable
fun FavoritesScreen(
    tracks: List<TrackEntity>,
    currentTrackId: Long?,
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
    var filter by remember { mutableStateOf(FavFilter.ALL) }

    val favoriteTracks = remember(tracks) {
        tracks.filter { it.isFavorite }
    }
    val displayed = remember(favoriteTracks, filter) {
        when (filter) {
            FavFilter.ALL -> favoriteTracks
            FavFilter.FLAC -> favoriteTracks.filter { it.isLossless }
            FavFilter.RARE -> favoriteTracks.sortedBy { it.playCount }
            FavFilter.TOP -> favoriteTracks.sortedByDescending { it.playCount }
        }
    }
    val totalMs = remember(favoriteTracks) { favoriteTracks.sumOf { it.durationMs } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        // Sculpted 3D Heart Hero Header (clean separation, zero text overlap!)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = if (pal.isLight) {
                                listOf(Color(0xFFF6D5CC), Color(0xFFF9EAE6), pal.background)
                            } else {
                                listOf(Color(0xFF5D201A), Color(0xFF2D1412), pal.background)
                            }
                        )
                    )
                    .padding(top = 28.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Canvas(modifier = Modifier.size(142.dp)) {
                    val w = size.width
                    val h = size.height

                    val shadowPath = buildHeartPath(w, h, offsetX = -6.dp.toPx(), offsetY = 5.dp.toPx())
                    drawPath(
                        path = shadowPath,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF6B0B0B).copy(alpha = 0.72f), Color(0xFF320606).copy(alpha = 0.35f)),
                            start = Offset(0f, h * 0.2f),
                            end = Offset(w, h)
                        )
                    )

                    val heartPath = buildHeartPath(w, h, offsetX = 0f, offsetY = 0f)
                    drawPath(
                        path = heartPath,
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFC1A8), Color(0xFFEC7C61), Color(0xFFC43E31)),
                            center = Offset(w * 0.56f, h * 0.32f),
                            radius = w * 0.74f
                        )
                    )
                    // Specular highlight strictly clipped INSIDE the heart path
                    clipPath(heartPath) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f),
                            radius = w * 0.19f,
                            center = Offset(w * 0.67f, h * 0.27f)
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Мне нравится",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = pal.textPrimary
                )
                Text(
                    text = "${favoriteTracks.size} треков · ${formatDurationHours(totalMs)}",
                    fontFamily = OxMonoFont,
                    fontSize = 12.sp,
                    color = pal.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TactileBox(
                            onClick = { if (displayed.isNotEmpty()) onShuffleTracks(displayed) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(pal.surface.copy(alpha = 0.78f))
                                .border(1.dp, pal.hairline, CircleShape)
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = "Перемешать", tint = pal.textPrimary)
                        }
                        Text("Перемешать", fontSize = 11.sp, color = pal.textSecondary)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            Icon(Icons.Default.PlayArrow, contentDescription = "Слушать", tint = pal.onAccent, modifier = Modifier.size(30.dp))
                        }
                        Text("Слушать", fontSize = 11.sp, color = pal.textPrimary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Filter Chips row
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(FavFilter.entries) { option ->
                    val selected = option == filter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) pal.surfaceElevated else pal.surface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) pal.textPrimary.copy(alpha = 0.75f) else pal.hairline,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable { filter = option }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = option.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) pal.textPrimary else pal.textSecondary
                        )
                    }
                }
            }
        }

        if (displayed.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Пока здесь пусто",
                        style = MaterialTheme.typography.titleMedium,
                        color = pal.textPrimary
                    )
                    Text(
                        text = "Ставьте сердечко понравившимся трекам — они появятся в этой коллекции.",
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary
                    )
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
                    onShareOverWifi = onShareOverWifi?.let { cb -> { cb(track) } },
                    onShowInspector = { onShowInspector(track) }
                )
            }
        }
    }
}

private fun buildHeartPath(w: Float, h: Float, offsetX: Float, offsetY: Float): Path {
    return Path().apply {
        val cx = w / 2f + offsetX
        val topY = h * 0.28f + offsetY
        val bottomY = h * 0.86f + offsetY
        moveTo(cx, bottomY)
        cubicTo(
            w * 0.08f + offsetX, h * 0.62f + offsetY,
            w * 0.02f + offsetX, h * 0.20f + offsetY,
            w * 0.30f + offsetX, h * 0.14f + offsetY
        )
        cubicTo(
            w * 0.42f + offsetX, h * 0.12f + offsetY,
            cx - w * 0.03f, h * 0.20f + offsetY,
            cx, topY
        )
        cubicTo(
            cx + w * 0.03f, h * 0.20f + offsetY,
            w * 0.58f + offsetX, h * 0.12f + offsetY,
            w * 0.70f + offsetX, h * 0.14f + offsetY
        )
        cubicTo(
            w * 0.98f + offsetX, h * 0.20f + offsetY,
            w * 0.92f + offsetX, h * 0.62f + offsetY,
            cx, bottomY
        )
        close()
    }
}
