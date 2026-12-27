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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OX_THEMES
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import xyz.x91m0n.oxsong.ui.theme.paletteFor

@Composable
fun SettingsScreen(
    settings: AppSettings,
    prefetchStatus: String?,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenThemes: () -> Unit,
    onOpenAnimationLab: () -> Unit = {},
    onOpenCacheCompiler: () -> Unit = {},
    onOpenFolders: () -> Unit,
    onOpenImportPlaylists: () -> Unit = {},
    onOpenShuffleLab: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onStartPrefetch: () -> Unit,
    onResetStats: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShowAbout: () -> Unit
) {
    val pal = LocalOxPalette.current
    var query by remember { mutableStateOf("") }
    var aboutTapCount by remember { mutableIntStateOf(0) }
    var devExpanded by remember { mutableStateOf(settings.devModeEnabled) }
    val q = query.trim().lowercase()
    fun matches(text: String) = q.isEmpty() || text.lowercase().contains(q)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
                }
                Text("Настройки", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = pal.textMuted)
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Найти настройку", color = pal.textMuted)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = pal.textPrimary),
                        cursorBrush = SolidColor(pal.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (matches("внешний вид тема снег новый год режим минимализм волна цвет анимации песочница sandbox")) {
            item { SettingsSection("Внешний вид") }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                ) {
                    SettingsActionRow(
                        icon = Icons.Default.Animation,
                        title = "Лаборатория анимаций (Sandbox)",
                        subtitle = "${settings.playerOpenStyle.labelRu} · ${settings.coverSwitchStyle.labelRu}",
                        onClick = onOpenAnimationLab
                    )
                    SettingsActionRow(
                        icon = Icons.Default.Palette,
                        title = "Темы, режим и снегопад",
                        subtitle = "${paletteFor(settings.themeId).nameRu} · ${settings.uiMode.labelRu} (${OX_THEMES.size} тем)",
                        onClick = onOpenThemes
                    )
                    SettingsToggleRow(
                        icon = Icons.Default.Palette,
                        title = "Акцент из обложки",
                        subtitle = "Подстраивает цвет кнопок под альбом",
                        checked = settings.useDynamicCoverAccent,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(useDynamicCoverAccent = on) } }
                    )
                    SettingsToggleRow(
                        icon = Icons.Default.GraphicEq,
                        title = "Волновая шкала перемотки",
                        subtitle = "Вместо гладкой полосы",
                        checked = settings.showWaveformSeekbar,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(showWaveformSeekbar = on) } }
                    )
                }
            }
        }

        if (matches("библиотека папки telegram загрузки кэш тексты фото плейлисты импорт oto music m3u")) {
            item { SettingsSection("Библиотека и кэш") }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                ) {
                    SettingsActionRow(
                        icon = Icons.Default.Folder,
                        title = "Папки с музыкой",
                        subtitle = "Исключить Telegram/Загрузки или вынести папку как альбом",
                        onClick = onOpenFolders
                    )
                    SettingsActionRow(
                        icon = Icons.Default.LibraryMusic,
                        title = "Импорт плейлистов из Oto Music",
                        subtitle = "Автопоиск на телефоне или выбор файлов .m3u / .m3u8 / .zip",
                        onClick = onOpenImportPlaylists
                    )
                    SettingsToggleRow(
                        icon = Icons.Default.CloudDownload,
                        title = "Тексты и фото артистов из сети",
                        subtitle = "LRCLIB (караоке) и Deezer с кэшем",
                        checked = settings.autoFetchOnlineMetadata,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(autoFetchOnlineMetadata = on) } }
                    )
                    SettingsActionRow(
                        icon = Icons.Default.Bolt,
                        title = "Компиляция медиа-кэша",
                        subtitle = prefetchStatus ?: "Обложки 160+720, фото артистов, тексты и FLAC",
                        onClick = onOpenCacheCompiler
                    )
                }
            }
        }

        if (matches("воспроизведение аудио crossfade затухание эквалайзер перемешивание")) {
            item { SettingsSection("Воспроизведение") }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                ) {
                    SettingsActionRow(
                        icon = Icons.Default.Shuffle,
                        title = "Перемешивание",
                        subtitle = "Сейчас: ${settings.shuffleMode.titleRu}",
                        onClick = onOpenShuffleLab
                    )
                    SettingsActionRow(
                        icon = Icons.Default.GraphicEq,
                        title = "Эквалайзер и ReplayGain",
                        subtitle = "10-полосный Float32 DSP + автопрофили",
                        onClick = onOpenEqualizer
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Плавное затухание (Crossfade)", style = MaterialTheme.typography.bodyMedium, color = pal.textPrimary)
                            Text("${settings.crossfadeSec} сек", color = pal.accent)
                        }
                        Slider(
                            value = settings.crossfadeSec.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(crossfadeSec = v.toInt()) } },
                            valueRange = 0f..12f,
                            steps = 11
                        )
                    }
                }
            }
        }

        if (matches("приложение резервная копия бэкап восстановление о приложении разработчик dev reset сброс")) {
            item { SettingsSection("Приложение") }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                ) {
                    SettingsActionRow(Icons.Default.CloudUpload, "Экспорт резервной копии (JSON)", "Настройки, плейлисты и история", onExportBackup)
                    SettingsActionRow(Icons.Default.CloudUpload, "Восстановить из JSON", "Загрузить сохранённую копию", onImportBackup)
                    SettingsActionRow(
                        icon = Icons.Default.Info,
                        title = "О приложении 0xSong",
                        subtitle = "Версия 3.9 · Open DSP" + if (aboutTapCount in 1..4) " (${5 - aboutTapCount} до Dev Mode)" else "",
                        onClick = {
                            aboutTapCount++
                            if (aboutTapCount >= 5) devExpanded = true
                            else onShowAbout()
                        }
                    )
                }
            }
        }

        // Hidden Developer Mode section (tucked quietly at the very bottom)
        if (devExpanded) {
            item { SettingsSection("Для разработчиков") }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.surface)
                        .border(1.dp, pal.danger.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .padding(bottom = 8.dp)
                ) {
                    SettingsToggleRow(
                        icon = Icons.Default.DeveloperMode,
                        title = "Dev Mode (не считать скипы и прослушивания)",
                        subtitle = "Удобно при тестировании анимаций и интерфейса",
                        checked = settings.devModeEnabled,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(devModeEnabled = on) } }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onResetStats) {
                            Text("Сбросить статистику и скипы разом", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.danger)
                        }
                    }
                }
            }
        } else {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "dev",
                        fontFamily = OxMonoFont,
                        fontSize = 10.sp,
                        color = pal.textMuted.copy(alpha = 0.35f),
                        modifier = Modifier
                            .clickable { devExpanded = true }
                            .padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String) {
    val pal = LocalOxPalette.current
    Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 2.dp))
}

@Composable
private fun SettingsToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val pal = LocalOxPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = pal.accent, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(pal.surfaceElevated).padding(8.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val pal = LocalOxPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = pal.accent, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(pal.surfaceElevated).padding(8.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = pal.textMuted)
    }
}
