package xyz.x91m0n.oxsong.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamInspectorSheet(
    track: TrackEntity,
    tags: Map<String, String>,
    onDismiss: () -> Unit
) {
    val pal = LocalOxPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pal.surface,
        contentColor = pal.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Инспектор потока и тегов",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = pal.textPrimary
            )
            Text(
                text = "${track.title} — ${track.artist}",
                style = MaterialTheme.typography.bodySmall,
                color = pal.textSecondary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecCell("Кодек", if (track.isLossless) "${track.codecLabel} (Lossless)" else track.codecLabel, Modifier.weight(1f))
                SpecCell("Битрейт", if (track.bitrateBps > 0) "${track.bitrateBps / 1000} kb/s" else "—", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecCell(
                    "Частота / Бит",
                    buildString {
                        if (track.sampleRateHz > 0) append("%.1f kHz".format(track.sampleRateHz / 1000.0)) else append("—")
                        if (track.bitDepth > 0) append(" · ${track.bitDepth}-bit")
                    },
                    Modifier.weight(1f)
                )
                SpecCell("ReplayGain", track.replayGainTrackDb?.let { "%.2f dB".format(it) } ?: "Нет тега", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecCell("Размер", formatBytes(track.sizeBytes), Modifier.weight(1f))
                SpecCell("Каналы", when (track.channels) { 1 -> "Mono (1.0)"; 2 -> "Stereo (2.0)"; else -> "${track.channels} ch" }, Modifier.weight(1f))
            }
            SpecCell("Путь к файлу", "${track.folderPath}/${track.fileName}", Modifier.fillMaxWidth())

            if (tags.isNotEmpty()) {
                HorizontalDivider(color = pal.hairline)
                Text("Vorbis / FLAC теги (${tags.size})", style = MaterialTheme.typography.labelLarge, color = pal.textPrimary)
                tags.entries.take(24).forEach { (k, v) ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(k, fontSize = 11.sp, fontFamily = OxMonoFont, color = pal.accent)
                        Text(v.take(180), style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SpecCell(label: String, value: String, modifier: Modifier = Modifier) {
    val pal = LocalOxPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(pal.surfaceElevated)
            .border(1.dp, pal.hairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, fontSize = 11.sp, color = pal.textMuted)
        Text(value, fontSize = 12.sp, fontFamily = OxMonoFont, fontWeight = FontWeight.Medium, color = pal.textPrimary)
    }
}
