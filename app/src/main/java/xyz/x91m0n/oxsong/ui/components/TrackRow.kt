package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.scanner.TrackThumbKey
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

@Composable
fun TrackRow(
    track: TrackEntity,
    isActive: Boolean = false,
    badgeOverride: String? = null,
    lyricSnippet: String? = null,
    onClick: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onToggleShuffleExclude: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onShareOverWifi: (() -> Unit)? = null,
    onShowInspector: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pal = LocalOxPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (isActive) pal.accent.copy(alpha = 0.08f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(
                    1.dp,
                    if (isActive) pal.accent.copy(alpha = 0.55f) else pal.hairline,
                    RoundedCornerShape(10.dp)
                )
        ) {
            AlbumArtThumb(
                uri = track.albumArtUri,
                contentUri = track.contentUri,
                trackId = track.id,
                size = 48.dp,
                cornerRadius = 10.dp,
                sizePx = 160
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isActive) pal.accent else pal.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Subtle, refined inline format marker (no loud colored pill box!)
            val subtitle = buildString {
                append(track.artist)
                append(" · ")
                append(formatTimeMs(track.durationMs))
                if (track.isLossless) {
                    append(" · ")
                    append(track.codecLabel.lowercase())
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = pal.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!lyricSnippet.isNullOrBlank()) {
                Text(
                    text = "«$lyricSnippet»",
                    fontSize = 11.sp,
                    fontStyle = FontStyle.Italic,
                    color = pal.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }

        if (badgeOverride != null) {
            Text(
                text = badgeOverride,
                fontSize = 10.sp,
                fontFamily = OxMonoFont,
                color = pal.textMuted,
                modifier = Modifier.padding(end = 4.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Меню",
                    tint = pal.textMuted
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(pal.surfaceElevated)
            ) {
                onPlayNext?.let {
                    DropdownMenuItem(
                        text = { Text("Включить следующим", color = pal.textPrimary) },
                        onClick = { menuExpanded = false; it() }
                    )
                }
                onAddToQueue?.let {
                    DropdownMenuItem(
                        text = { Text("Добавить в очередь", color = pal.textPrimary) },
                        onClick = { menuExpanded = false; it() }
                    )
                }
                onAddToPlaylist?.let {
                    DropdownMenuItem(
                        text = { Text("В плейлист…", color = pal.textPrimary) },
                        onClick = { menuExpanded = false; it() }
                    )
                }
                onRemoveFromPlaylist?.let {
                    DropdownMenuItem(
                        text = { Text("Убрать из плейлиста", color = pal.danger) },
                        onClick = { menuExpanded = false; it() }
                    )
                }
                onShareOverWifi?.let {
                    DropdownMenuItem(
                        text = { Text("Отправить по Wi-Fi", color = pal.textPrimary) },
                        onClick = { menuExpanded = false; it() }
                    )
                }
                onToggleFavorite?.let {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (track.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (track.isFavorite) pal.danger else pal.textSecondary
                            )
                        },
                        text = { Text(if (track.isFavorite) "Убрать из избранного" else "В избранное", color = pal.textPrimary) },
                        onClick = { menuExpanded = false; it() }
                    )
                }
                onToggleShuffleExclude?.let {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (track.isExcludedFromShuffle) "Вернуть в перемешивание" else "Не ставить в перемешивании",
                                color = pal.textPrimary
                            )
                        },
                        onClick = { menuExpanded = false; it() }
                    )
                }
                onShowInspector?.let {
                    DropdownMenuItem(
                        text = { Text("Сведения о файле", color = pal.textPrimary) },
                        onClick = { menuExpanded = false; it() }
                    )
                }
            }
        }
    }
}

/**
 * Hardware-accelerated MediaStore thumbnail renderer backed by Coil's 256MB disk + 35% RAM cache.
 */
@Composable
fun AlbumArtThumb(
    uri: String?,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    sizePx: Int = 160,
    crossfadeMs: Int = 0,
    contentUri: String? = null,
    trackId: Long? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pal = LocalOxPalette.current
    val shape = RoundedCornerShape(cornerRadius)

    val request = remember(uri, contentUri, trackId, sizePx, crossfadeMs) {
        if (uri.isNullOrBlank() && contentUri.isNullOrBlank()) null
        else if (uri?.startsWith("http") == true || contentUri?.startsWith("http") == true) {
            val httpUrl = if (uri?.startsWith("http") == true) uri else contentUri
            ImageRequest.Builder(context)
                .data(httpUrl)
                .size(sizePx, sizePx)
                .allowRgb565(true)
                .apply {
                    if (crossfadeMs > 0) crossfade(crossfadeMs) else crossfade(false)
                }
                .build()
        } else if (!contentUri.isNullOrBlank() && !uri.isNullOrBlank() && trackId != null) {
            val cacheKey = "thumb_${trackId}_$sizePx"
            ImageRequest.Builder(context)
                .data(TrackThumbKey(contentUri, uri, sizePx))
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .apply {
                    if (sizePx > 160) {
                        placeholderMemoryCacheKey("thumb_${trackId}_160")
                    }
                    if (crossfadeMs > 0) crossfade(crossfadeMs) else crossfade(false)
                }
                .build()
        } else {
            val cacheKey = "${uri}_$sizePx"
            ImageRequest.Builder(context)
                .data(uri)
                .size(sizePx, sizePx)
                .allowRgb565(true)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .apply {
                    if (crossfadeMs > 0) crossfade(crossfadeMs) else crossfade(false)
                }
                .build()
        }
    }

    var showFallbackIcon by remember(request) { mutableStateOf(request == null) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(pal.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        if (showFallbackIcon) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = pal.textMuted.copy(alpha = 0.50f),
                modifier = Modifier.size(size * 0.38f)
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { showFallbackIcon = false },
                onError = { showFallbackIcon = true },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
