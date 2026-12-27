package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OX_THEMES
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

@Composable
fun OxSongDrawerContent(
    currentTrack: TrackEntity?,
    trackCount: Int,
    folderCount: Int,
    queueCount: Int,
    activeDeviceBadge: String,
    activeRoute: String,
    cacheCompilingPercent: Int? = null,
    p2pLive: Boolean = false,
    onNavigate: (String) -> Unit,
    onRescan: () -> Unit,
    onShowAbout: () -> Unit
) {
    val pal = LocalOxPalette.current

    ModalDrawerSheet(
        drawerContainerColor = pal.surface,
        drawerContentColor = pal.textPrimary,
        modifier = Modifier.width(304.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            if (currentTrack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(pal.surfaceElevated)
                        .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtThumb(uri = currentTrack.albumArtUri, size = 46.dp, cornerRadius = 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            } else {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        text = "0xSong",
                        style = MaterialTheme.typography.headlineMedium,
                        color = pal.textPrimary
                    )
                    Text(
                        text = pal.nameRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.accent
                    )
                }
            }

            DrawerItem(Icons.Default.LibraryMusic, "Библиотека", "$trackCount", false, activeRoute == "tracks") { onNavigate("tracks") }
            DrawerItem(Icons.Default.Folder, "Папки", "$folderCount", false, activeRoute == "folders") { onNavigate("folders") }
            DrawerItem(Icons.AutoMirrored.Filled.QueueMusic, "Очередь", "$queueCount", false, activeRoute == "queue") { onNavigate("queue") }
            DrawerItem(Icons.Default.Shuffle, "Перемешивание", null, true, activeRoute == "shuffle_lab") { onNavigate("shuffle_lab") }
            DrawerItem(Icons.Default.Equalizer, "Эквалайзер", activeDeviceBadge, false, activeRoute == "equalizer") { onNavigate("equalizer") }
            DrawerItem(Icons.Default.Timeline, "Audio DNA", null, false, activeRoute == "stats") { onNavigate("stats") }
            DrawerItem(
                Icons.Default.Wifi,
                "Wi-Fi и SyncPlay",
                if (p2pLive) "LIVE" else "P2P",
                p2pLive,
                activeRoute == "p2p_sync"
            ) { onNavigate("p2p_sync") }
            DrawerItem(Icons.Default.AutoAwesome, "Итоги года 2026", "2026", true, activeRoute == "year_review") { onNavigate("year_review") }
            DrawerItem(Icons.Default.Animation, "Лаборатория анимаций", "LAB", true, activeRoute == "animation_lab") { onNavigate("animation_lab") }
            DrawerItem(
                Icons.Default.Bolt,
                "Компиляция кэша",
                cacheCompilingPercent?.let { "$it%" } ?: "КЭШ",
                cacheCompilingPercent != null,
                activeRoute == "cache_compiler"
            ) { onNavigate("cache_compiler") }
            DrawerItem(Icons.Default.Palette, "Темы и атмосфера", "${OX_THEMES.size}", true, activeRoute == "themes") { onNavigate("themes") }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = pal.hairline)
            Spacer(Modifier.height(8.dp))

            DrawerItem(Icons.Default.Refresh, "Сканировать хранилище", null, false, false, onRescan)
            DrawerItem(Icons.Default.Settings, "Настройки", null, false, activeRoute == "settings") { onNavigate("settings") }
            DrawerItem(Icons.Default.Info, "О приложении", null, false, false, onShowAbout)

            Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.surfaceSubtle)
                    .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "0xSong · ${pal.nameRu}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = pal.textPrimary
                )
                Text(
                    text = "CSPRNG шаффл · FLAC · 10-band DSP",
                    fontSize = 11.sp,
                    fontFamily = OxMonoFont,
                    color = pal.textSecondary
                )
            }
        }
    }
}

@Composable
private fun DrawerItem(
    icon: ImageVector,
    label: String,
    trailing: String? = null,
    trailingIsAccent: Boolean = false,
    selected: Boolean,
    onClick: () -> Unit
) {
    val pal = LocalOxPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) pal.surfaceElevated else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) pal.accent else pal.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = pal.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailing != null) {
            Text(
                text = trailing,
                fontSize = 11.sp,
                fontFamily = OxMonoFont,
                color = if (trailingIsAccent) pal.accent else pal.textMuted
            )
        }
    }
}
