package xyz.x91m0n.oxsong.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import xyz.x91m0n.oxsong.data.scanner.LrcParser
import xyz.x91m0n.oxsong.playback.PlaybackUiState
import xyz.x91m0n.oxsong.ui.components.SleekSeekBar
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.components.formatTimeMs
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import kotlin.math.abs

/**
 * Fullscreen Apple/Yandex-Music-style word-by-word karaoke lyrics screen with
 * smooth 60 FPS clock interpolation, distant-line soft blur (Android 12+),
 * and an integrated Audio Output Switcher (Bluetooth / Headphones / USB DAC / Speaker).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KaraokeLyricsScreen(
    state: PlaybackUiState,
    positionMsFlow: StateFlow<Long>,
    dominantBackdropColor: Color?,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onRefreshOnline: () -> Unit,
    onImportLrc: () -> Unit,
    onEditLyrics: () -> Unit = {}
) {
    val pal = LocalOxPalette.current
    val context = LocalContext.current
    val track = state.currentTrack ?: return
    val basePosMs by positionMsFlow.collectAsState()

    // Smooth ~30 FPS interpolated playback clock for silky word-by-word sweep
    var smoothPosMs by remember { mutableLongStateOf(basePosMs) }
    LaunchedEffect(basePosMs, state.isPlaying, state.speed) {
        smoothPosMs = basePosMs
        if (!state.isPlaying) return@LaunchedEffect
        val startWall = System.currentTimeMillis()
        while (true) {
            delay(32L)
            val delta = ((System.currentTimeMillis() - startWall) * state.speed).toLong()
            smoothPosMs = (basePosMs + delta).coerceAtMost(state.durationMs.coerceAtLeast(basePosMs))
        }
    }

    var showOutputSheet by remember { mutableStateOf(false) }

    val deviceIcon = when (state.activeDeviceBadge) {
        "BT" -> Icons.Default.BluetoothAudio
        "DAC" -> Icons.Default.Usb
        "AUX" -> Icons.Default.Headphones
        else -> Icons.Default.Speaker
    }

    val topTint = if (!pal.isLight && dominantBackdropColor != null) {
        dominantBackdropColor.copy(alpha = 0.55f)
    } else {
        pal.surfaceElevated
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
            .background(Brush.verticalGradient(listOf(topTint, pal.background, pal.background)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with Audio Output Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TactileBox(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(pal.surface.copy(alpha = 0.7f))
                        .border(1.dp, pal.hairline, CircleShape)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Закрыть", tint = pal.textPrimary)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TactileBox(
                        onClick = onEditLyrics,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(pal.surface.copy(alpha = 0.78f))
                            .border(1.dp, pal.hairline, CircleShape)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Редактировать текст", tint = pal.textPrimary, modifier = Modifier.size(16.dp))
                    }

                    // Audio Output Switcher button (Bluetooth / Headphones / Speaker)
                    TactileBox(
                        onClick = { showOutputSheet = true },
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.surface.copy(alpha = 0.78f))
                            .border(1.dp, pal.hairline, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(deviceIcon, contentDescription = "Вывод звука", tint = pal.accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = state.activeDeviceBadge,
                                fontFamily = OxMonoFont,
                                fontSize = 10.sp,
                                color = pal.textPrimary
                            )
                        }
                    }
                }
            }

            // Fullscreen Karaoke Lyrics Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    state.lyricsLoading -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = pal.accent, strokeWidth = 2.dp)
                            Text("Загружаем текст…", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                        }
                    }
                    state.lyrics.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Text("Текст пока не найден", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                            Text(
                                "Попробуйте поиск онлайн (LRCLIB) или вставьте .lrc вручную.",
                                style = MaterialTheme.typography.bodySmall,
                                color = pal.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onRefreshOnline) { Text("Найти в сети", color = pal.accent) }
                                TextButton(onClick = onEditLyrics) { Text("Редактор", color = pal.textPrimary) }
                                TextButton(onClick = onImportLrc) { Text("Вставить .lrc", color = pal.textSecondary) }
                            }
                        }
                    }
                    else -> {
                        val activeIdx = remember(state.lyrics, smoothPosMs) {
                            LrcParser.findActiveLineIndex(state.lyrics, smoothPosMs)
                        }
                        val listState = rememberLazyListState()
                        LaunchedEffect(activeIdx) {
                            if (activeIdx >= 0) {
                                listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 48.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            itemsIndexed(state.lyrics, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                                val dist = if (activeIdx >= 0) abs(idx - activeIdx) else 1
                                val isActive = idx == activeIdx
                                val alpha by animateFloatAsState(
                                    targetValue = when {
                                        isActive -> 1f
                                        dist == 1 -> 0.56f
                                        dist == 2 -> 0.34f
                                        else -> 0.22f
                                    },
                                    animationSpec = tween(220),
                                    label = "lyricAlpha"
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isActive) 1.03f else 0.98f,
                                    animationSpec = tween(220),
                                    label = "lyricScale"
                                )

                                val blurMod = if (!isActive && dist >= 2 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Modifier.blur(1.8.dp)
                                } else Modifier

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            this.alpha = alpha
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .then(blurMod)
                                        .clickable(enabled = line.isSynced) { onSeek(line.timeMs) }
                                ) {
                                    if (isActive && line.words.isNotEmpty()) {
                                        val activeWordIdx = LrcParser.findActiveWordIndex(line, smoothPosMs)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            line.words.forEachIndexed { wIdx, word ->
                                                val wordColor = when {
                                                    wIdx < activeWordIdx -> pal.textPrimary
                                                    wIdx == activeWordIdx -> pal.accent
                                                    else -> pal.textPrimary.copy(alpha = 0.42f)
                                                }
                                                Text(
                                                    text = word.text,
                                                    fontSize = 25.sp,
                                                    lineHeight = 32.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = wordColor
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = line.text,
                                            fontSize = if (isActive) 25.sp else 21.sp,
                                            lineHeight = if (isActive) 32.sp else 28.sp,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                            color = pal.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact bottom playback bar inside karaoke
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pal.surface.copy(alpha = 0.65f))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val duration = state.durationMs.coerceAtLeast(1L)
                val progress = (smoothPosMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                SleekSeekBar(
                    progress = progress,
                    accentColor = pal.accent,
                    trackColor = pal.textMuted.copy(alpha = 0.3f),
                    onSeek = { pct -> onSeek((pct * duration).toLong()) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatTimeMs(smoothPosMs), fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textSecondary)
                    TactileBox(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(pal.accent)
                    ) {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Играть",
                            tint = pal.onAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TactileBox(onClick = onRefreshOnline, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = "Обновить текст", tint = pal.textMuted, modifier = Modifier.size(18.dp))
                        }
                        Text(formatTimeMs(duration), fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textSecondary)
                    }
                }
            }
        }
    }

    // Audio Output Switcher BottomSheet
    if (showOutputSheet) {
        val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
        var currentVol by remember {
            mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat())
        }
        val outputs = remember(showOutputSheet) {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
                it.type in setOf(
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_USB_DEVICE,
                    AudioDeviceInfo.TYPE_USB_HEADSET
                )
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showOutputSheet = false },
            containerColor = pal.surface,
            contentColor = pal.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Вывод звука", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = pal.accent)
                    Slider(
                        value = currentVol,
                        onValueChange = { v ->
                            currentVol = v
                            audioManager.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                (v * maxVol).toInt().coerceIn(0, maxVol),
                                0
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                outputs.forEach { dev ->
                    val label = when (dev.type) {
                        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Динамик телефона"
                        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Проводные наушники"
                        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> dev.productName?.toString().orEmpty().ifBlank { "USB-C DAC" }
                        else -> dev.productName?.toString().orEmpty().ifBlank { "Bluetooth" }
                    }
                    val active = label.contains(state.activeDeviceLabel, ignoreCase = true) ||
                        (dev.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER && state.activeDeviceBadge == "SPK")
                    val icon = when (dev.type) {
                        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET -> Icons.Default.BluetoothAudio
                        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> Icons.Default.Usb
                        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> Icons.Default.Headphones
                        else -> Icons.Default.Speaker
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) pal.accent.copy(alpha = 0.14f) else pal.surfaceElevated)
                            .border(1.dp, if (active) pal.accent.copy(alpha = 0.6f) else pal.hairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = if (active) pal.accent else pal.textSecondary)
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = pal.textPrimary, modifier = Modifier.weight(1f))
                        if (active) {
                            Text("Активно", fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.accent)
                        }
                    }
                }

                // Open Android's native media output / Bluetooth switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.accent)
                        .clickable {
                            showOutputSheet = false
                            val opened = runCatching {
                                context.startActivity(
                                    Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.isSuccess
                            if (!opened) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("Переключить устройство Bluetooth / Audio", style = MaterialTheme.typography.labelLarge, color = pal.onAccent)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
