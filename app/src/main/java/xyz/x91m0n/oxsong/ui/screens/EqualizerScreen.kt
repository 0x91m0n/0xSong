package xyz.x91m0n.oxsong.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.prefs.ReplayGainMode
import xyz.x91m0n.oxsong.playback.PlaybackUiState
import xyz.x91m0n.oxsong.playback.dsp.AudioDeviceMonitor
import xyz.x91m0n.oxsong.playback.dsp.EqPresets
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(
    state: PlaybackUiState,
    replayGainMode: ReplayGainMode,
    onBack: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onChangePreamp: (Float) -> Unit,
    onChangeBand: (Int, Float) -> Unit,
    onApplyPreset: (String, Float, List<Float>) -> Unit,
    onSelectDeviceProfile: (String, String) -> Unit,
    onChangeReplayGain: (ReplayGainMode) -> Unit
) {
    val pal = LocalOxPalette.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
                    }
                    Column {
                        Text("Эквалайзер 10-Band", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                        Text("Float32 Biquad · ${state.activeDeviceLabel}", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                    }
                }
                Switch(checked = state.eqEnabled, onCheckedChange = onToggleEq)
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Профиль выхода (автопереключение)", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioDeviceMonitor.DEFAULT_PROFILES.forEach { dev ->
                        val active = state.activeDeviceKey == dev.key ||
                            (dev.key == "bt:default" && state.activeDeviceKey.startsWith("bt:"))
                        Text(
                            text = "${dev.shortBadge} · ${dev.label}",
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) pal.onAccent else pal.textPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) pal.accent else pal.surfaceElevated)
                                .border(1.dp, if (active) pal.accent else pal.hairline, RoundedCornerShape(10.dp))
                                .clickable { onSelectDeviceProfile(dev.key, dev.label) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ReplayGain", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReplayGainMode.entries.forEach { mode ->
                        val selected = mode == replayGainMode
                        Text(
                            text = mode.name,
                            fontSize = 11.sp,
                            fontFamily = OxMonoFont,
                            color = if (selected) pal.onAccent else pal.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) pal.accent else pal.surfaceElevated)
                                .clickable { onChangeReplayGain(mode) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.hairline, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Preamp", fontWeight = FontWeight.Medium, color = pal.textPrimary)
                    Text("%+.1f dB".format(state.eqPreampDb), fontFamily = OxMonoFont, color = pal.accent)
                }
                Slider(value = state.eqPreampDb, onValueChange = onChangePreamp, valueRange = -12f..6f, enabled = state.eqEnabled)

                EqPresets.LABELS.forEachIndexed { idx, label ->
                    val gain = state.eqBands.getOrElse(idx) { 0f }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.textSecondary, modifier = Modifier.width(34.dp))
                        Slider(value = gain, onValueChange = { onChangeBand(idx, it) }, valueRange = -12f..12f, enabled = state.eqEnabled, modifier = Modifier.weight(1f))
                        Text("%+.1f".format(gain), fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.textPrimary, textAlign = TextAlign.End, modifier = Modifier.width(38.dp))
                    }
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EqPresets.PRESETS.forEach { (name, pair) ->
                    val active = state.eqPresetName == name
                    Text(
                        text = name,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) pal.onAccent else pal.textPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) pal.accent else pal.surface)
                            .border(1.dp, if (active) pal.accent else pal.hairline, RoundedCornerShape(10.dp))
                            .clickable { onApplyPreset(name, pair.first, pair.second) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
