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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.data.prefs.AppThemeId
import xyz.x91m0n.oxsong.data.prefs.SnowfallMode
import xyz.x91m0n.oxsong.data.prefs.UiMode
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OX_THEMES
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import xyz.x91m0n.oxsong.ui.theme.OxThemePalette

@Composable
fun ThemesScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSelectTheme: (AppThemeId) -> Unit,
    onSelectUiMode: (UiMode) -> Unit,
    onUpdateSnowfall: (SnowfallMode) -> Unit,
    onToggleDynamicCover: (Boolean) -> Unit
) {
    val pal = LocalOxPalette.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = pal.textPrimary
                    )
                }
                Column {
                    Text(
                        text = "Темы и атмосфера",
                        style = MaterialTheme.typography.titleLarge,
                        color = pal.textPrimary
                    )
                    Text(
                        text = "${OX_THEMES.size} авторских тем · 3 новогодних",
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary
                    )
                }
            }
        }

        // UI Mode Selector (Волна / Минимализм / Студия)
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
                Text("Режим интерфейса", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UiMode.entries.forEach { mode ->
                        val selected = settings.uiMode == mode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) pal.accent else pal.surfaceElevated)
                                .border(1.dp, if (selected) pal.accent else pal.hairline, RoundedCornerShape(12.dp))
                                .clickable { onSelectUiMode(mode) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = mode.labelRu,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) pal.onAccent else pal.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = settings.uiMode.subtitleRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = pal.textSecondary
                )
            }
        }

        // Atmosphere Controls Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.AcUnit,
                            contentDescription = null,
                            tint = pal.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Снегопад на фоне",
                            style = MaterialTheme.typography.titleSmall,
                            color = pal.textPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            SnowfallMode.AUTO to "Авто",
                            SnowfallMode.ON to "Вкл",
                            SnowfallMode.OFF to "Выкл"
                        ).forEach { (mode, label) ->
                            val selected = settings.snowfallMode == mode
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontFamily = OxMonoFont,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) pal.onAccent else pal.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) pal.accent else pal.surfaceElevated)
                                    .border(1.dp, if (selected) pal.accent else pal.hairline, RoundedCornerShape(8.dp))
                                    .clickable { onUpdateSnowfall(mode) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Акцент из обложки трека",
                            style = MaterialTheme.typography.titleSmall,
                            color = pal.textPrimary
                        )
                        Text(
                            text = "Подстраивает цвет кнопок под текущий альбом",
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary
                        )
                    }
                    Switch(
                        checked = settings.useDynamicCoverAccent,
                        onCheckedChange = onToggleDynamicCover
                    )
                }
            }
        }

        // 2-column theme cards
        val rows = OX_THEMES.chunked(2)
        rows.forEach { pair ->
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { theme ->
                        ThemePreviewCard(
                            theme = theme,
                            selected = theme.id == settings.themeId,
                            onClick = { onSelectTheme(theme.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    theme: OxThemePalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBorder = if (selected) theme.accent else theme.hairline

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(theme.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = activeBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mini Live Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(theme.background)
                .border(1.dp, theme.hairline, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            if (theme.isNewYear) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pts = listOf(
                        Offset(0.18f, 0.22f) to 2.2f,
                        Offset(0.76f, 0.16f) to 1.8f,
                        Offset(0.62f, 0.34f) to 1.5f,
                        Offset(0.88f, 0.44f) to 2.4f,
                        Offset(0.32f, 0.56f) to 1.4f
                    )
                    pts.forEach { (p, r) ->
                        drawCircle(
                            color = theme.snowColor.copy(alpha = 0.45f),
                            radius = r * density,
                            center = Offset(p.x * size.width, p.y * size.height)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "0xSong",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.textPrimary
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(theme.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = theme.onAccent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    } else if (theme.badgeRu != null) {
                        Text(
                            text = theme.badgeRu,
                            fontSize = 8.sp,
                            fontFamily = OxMonoFont,
                            color = theme.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(theme.accent.copy(alpha = 0.16f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                // Mini player bar inside preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.surfaceElevated)
                        .border(1.dp, theme.hairline, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(theme.textPrimary.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(theme.textSecondary.copy(alpha = 0.55f))
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(theme.secondary)
                        )
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(theme.accent)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                text = theme.nameRu,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = theme.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = theme.subtitleRu,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = theme.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
