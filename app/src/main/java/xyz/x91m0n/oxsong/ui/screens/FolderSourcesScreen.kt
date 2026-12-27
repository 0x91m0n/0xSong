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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

/**
 * Folder source manager:
 * - Toggle which folders are scanned into the library (easily hide Telegram / Downloads!)
 * - Mark any folder as a "dedicated album" so it disappears from general tracks and appears
 *   as its own clean album card in the Albums tab.
 */
@Composable
fun FolderSourcesScreen(
    allTracks: List<TrackEntity>,
    excludedPaths: Set<String>,
    folderAsAlbumPaths: Set<String>,
    onBack: () -> Unit,
    onToggleFolderIncluded: (String) -> Unit,
    onToggleFolderAsAlbum: (String) -> Unit,
    onQuickHideClutter: (Set<String>) -> Unit
) {
    val pal = LocalOxPalette.current
    val folders = remember(allTracks) {
        allTracks.groupBy { it.folderPath }
            .entries
            .map { (path, list) -> path to list.size }
            .sortedByDescending { it.second }
    }
    val clutterFolders = remember(folders) {
        val patterns = listOf("telegram", "whatsapp", "download", "recording", "notification", "ringtone", "alarm", "voice")
        folders.map { it.first }.filter { p ->
            val low = p.lowercase()
            patterns.any { low.contains(it) }
        }.toSet()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
                }
                Column {
                    Text("Папки с музыкой", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                    Text("Отключите лишние или вынесите папку в отдельный альбом", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                }
            }
        }

        if (clutterFolders.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable { onQuickHideClutter(clutterFolders) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.FilterAltOff, contentDescription = null, tint = pal.accent, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Скрыть Telegram / Загрузки (${clutterFolders.size})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.textPrimary
                        )
                        Text(
                            text = "Мгновенно исключит временные папки и чаты из библиотеки",
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary
                        )
                    }
                }
            }
        }

        items(folders, key = { it.first }) { (path, count) ->
            val shortName = path.trimEnd('/').substringAfterLast('/').ifBlank { path }
            val included = path !in excludedPaths
            val asAlbum = path in folderAsAlbumPaths

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.surface)
                    .border(1.dp, if (included) pal.hairline else pal.danger.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        tint = if (included) pal.accent else pal.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shortName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (included) pal.textPrimary else pal.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$count тр. · $path",
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(checked = included, onCheckedChange = { onToggleFolderIncluded(path) })
                }

                if (included) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (asAlbum) "Отображается как отдельный альбом" else "В общем списке треков",
                            fontSize = 11.sp,
                            color = if (asAlbum) pal.accent else pal.textMuted
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (asAlbum) pal.accent else pal.surfaceElevated)
                                .border(1.dp, if (asAlbum) pal.accent else pal.hairline, RoundedCornerShape(8.dp))
                                .clickable { onToggleFolderAsAlbum(path) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (asAlbum) "Отдельный альбом ✓" else "Как альбом",
                                fontFamily = OxMonoFont,
                                fontSize = 10.sp,
                                color = if (asAlbum) pal.onAccent else pal.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
