package xyz.x91m0n.oxsong.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.cache.CacheCompileOptions
import xyz.x91m0n.oxsong.data.cache.CacheCompileState
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.components.formatBytes
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import java.util.Locale

@Composable
fun CacheCompilerScreen(
    compileState: CacheCompileState,
    promptOnLaunch: Boolean,
    onBack: () -> Unit,
    onStartCompile: (CacheCompileOptions) -> Unit,
    onCancelCompile: () -> Unit,
    onTogglePromptOnLaunch: (Boolean) -> Unit,
    onClearCoverCache: () -> Unit
) {
    val pal = LocalOxPalette.current
    val h = compileState.health

    var optMeta by remember { mutableStateOf(true) }
    var optCovers by remember { mutableStateOf(true) }
    var optArtists by remember { mutableStateOf(true) }
    var optLyrics by remember { mutableStateOf(true) }

    val animProgress by animateFloatAsState(
        targetValue = compileState.progressFraction,
        animationSpec = tween(180),
        label = "compileProgress"
    )
    val anySelected = optMeta || optCovers || optArtists || optLyrics

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
                }
                Column {
                    Text("Компиляция медиа-кэша", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                    Text("Предварительный прогрев, как шейдеры перед игрой", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                }
            }
        }

        // Live Cache Health Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HealthTile("Метаданные", "${h.probedTracks} / ${h.totalTracks}", Modifier.weight(1f))
                    HealthTile("Обложки 160+720", "${h.compiledCoverTracks} / ${h.totalTracks}", Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HealthTile("Фото артистов", "${h.cachedArtists} / ${h.uniqueArtists}", Modifier.weight(1f))
                    HealthTile("Тексты песен", "${h.cachedLyricsTracks} / ${h.totalTracks}", Modifier.weight(1f))
                }
                Text(
                    text = "Постоянный кэш обложек на диске: ${formatBytes(h.diskCacheBytes)}",
                    fontFamily = OxMonoFont,
                    fontSize = 11.sp,
                    color = pal.textSecondary,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }

        // Shader-style Monospace Progress Console
        if (compileState.isRunning || compileState.isCompleted || compileState.wasCancelled) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.surfaceElevated)
                        .border(
                            1.dp,
                            if (compileState.isCompleted) pal.secondary.copy(alpha = 0.6f) else pal.accent.copy(alpha = 0.55f),
                            RoundedCornerShape(18.dp)
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val stageHeader = when {
                        compileState.isCompleted -> "КОМПИЛЯЦИЯ ЗАВЕРШЕНА"
                        compileState.wasCancelled -> "ОСТАНОВЛЕНО"
                        else -> "ЭТАП ${compileState.stageIndex}/${compileState.stageCount} · ${compileState.stageTitle.uppercase()}"
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stageHeader, fontFamily = OxMonoFont, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (compileState.isCompleted) pal.secondary else pal.accent)
                        Text("${compileState.progressPercent}%", fontFamily = OxMonoFont, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.textPrimary)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (compileState.isCompleted) 1f else animProgress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (compileState.isCompleted) pal.secondary else pal.accent)
                        )
                    }

                    Text(
                        text = compileState.currentLabel.ifBlank { "…" },
                        fontFamily = OxMonoFont,
                        fontSize = 11.sp,
                        color = pal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (compileState.isRunning) {
                        val speed = String.format(Locale.US, "%.1f", compileState.itemsPerSec)
                        Text(
                            text = "${compileState.done} / ${compileState.total}  ·  $speed шт/с  ·  ETA ~${compileState.etaSec}с",
                            fontFamily = OxMonoFont,
                            fontSize = 10.sp,
                            color = pal.textSecondary
                        )
                    }
                }
            }
        }

        // Toggleable Stages
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                    .padding(vertical = 6.dp)
            ) {
                StageCheckRow(
                    title = "Метаданные и FLAC",
                    subtitle = "Битрейт, частота, ReplayGain, встроенные тексты",
                    checked = optMeta,
                    enabled = !compileState.isRunning,
                    onToggle = { optMeta = it }
                )
                StageCheckRow(
                    title = "Обложки 160px + 720px",
                    subtitle = "Постоянный JPEG-кэш на диске — скролл без фризов",
                    checked = optCovers,
                    enabled = !compileState.isRunning,
                    onToggle = { optCovers = it }
                )
                StageCheckRow(
                    title = "Фото артистов (Deezer)",
                    subtitle = "Скачивание и прогрев портретов для плеера",
                    checked = optArtists,
                    enabled = !compileState.isRunning,
                    onToggle = { optArtists = it }
                )
                StageCheckRow(
                    title = "Тексты песен (LRCLIB)",
                    subtitle = "Караоке-субтитры и умный поиск по тексту офлайн",
                    checked = optLyrics,
                    enabled = !compileState.isRunning,
                    onToggle = { optLyrics = it }
                )
            }
        }

        // Primary CTA Button
        item {
            TactileBox(
                onClick = {
                    if (compileState.isRunning) {
                        onCancelCompile()
                    } else if (anySelected && h.totalTracks > 0) {
                        onStartCompile(
                            CacheCompileOptions(
                                probeMetadata = optMeta,
                                compileCovers = optCovers,
                                fetchArtistPhotos = optArtists,
                                fetchLyrics = optLyrics
                            )
                        )
                    }
                },
                pressedScale = 0.96f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        when {
                            compileState.isRunning -> pal.danger
                            anySelected && h.totalTracks > 0 -> pal.accent
                            else -> pal.surfaceElevated
                        }
                    )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (compileState.isRunning) Icons.Default.Stop else Icons.Default.Bolt,
                        contentDescription = null,
                        tint = if (compileState.isRunning || (anySelected && h.totalTracks > 0)) pal.onAccent else pal.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (compileState.isRunning) "Остановить компиляцию" else "Скомпилировать кэш",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (compileState.isRunning || (anySelected && h.totalTracks > 0)) pal.onAccent else pal.textMuted
                    )
                }
            }
        }

        // Opt-in launch prompt switch
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                    .clickable { onTogglePromptOnLaunch(!promptOnLaunch) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Предлагать компиляцию перед запуском", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
                    Text("Компактный баннер на главной, когда появились новые треки", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Switch(checked = promptOnLaunch, onCheckedChange = onTogglePromptOnLaunch)
            }
        }

        // Clear cover cache button
        item {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(
                    onClick = onClearCoverCache,
                    enabled = !compileState.isRunning
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = pal.danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Очистить кэш обложек", fontSize = 12.sp, color = pal.danger)
                }
            }
        }
    }
}

@Composable
private fun HealthTile(label: String, value: String, modifier: Modifier = Modifier) {
    val pal = LocalOxPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(pal.surface)
            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(value, fontFamily = OxMonoFont, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.accent, maxLines = 1)
        Text(label, fontSize = 11.sp, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StageCheckRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val pal = LocalOxPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onToggle(!checked) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onToggle,
            colors = CheckboxDefaults.colors(checkedColor = pal.accent, checkmarkColor = pal.onAccent)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
        }
    }
}
