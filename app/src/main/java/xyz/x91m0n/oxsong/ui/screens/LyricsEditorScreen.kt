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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.search.SmartSearchEngine
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont
import java.util.Locale

private data class EditableLyricLine(
    val timeMs: Long?,
    val text: String
)

private val LRC_LINE_REGEX = Regex("""^\s*\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]\s*(.*)$""")

private fun parseRawToEditable(raw: String): List<EditableLyricLine> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<EditableLyricLine>()
    for (rawLine in raw.lineSequence()) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) continue
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && !LRC_LINE_REGEX.matches(trimmed) && trimmed.contains(":")) {
            continue
        }
        val m = LRC_LINE_REGEX.find(trimmed)
        if (m != null) {
            val min = m.groupValues[1].toLongOrNull() ?: 0L
            val sec = m.groupValues[2].toLongOrNull() ?: 0L
            val fracRaw = m.groupValues[3]
            val fracMs = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val cleanBody = SmartSearchEngine.stripLyricTags(m.groupValues[4])
            if (cleanBody.isNotEmpty()) {
                result += EditableLyricLine(timeMs = min * 60_000L + sec * 1_000L + fracMs, text = cleanBody)
            }
        } else {
            val cleanBody = SmartSearchEngine.stripLyricTags(trimmed)
            if (cleanBody.isNotEmpty()) {
                result += EditableLyricLine(timeMs = null, text = cleanBody)
            }
        }
    }
    return result
}

private fun formatLrcStamp(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val min = safe / 60_000L
    val sec = (safe % 60_000L) / 1_000L
    val cs = (safe % 1_000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", min, sec, cs)
}

private fun serializeEditableToLrc(lines: List<EditableLyricLine>): String {
    return lines.joinToString("\n") { line ->
        if (line.timeMs != null) "[${formatLrcStamp(line.timeMs)}] ${line.text}"
        else line.text
    }
}

@Composable
fun LyricsEditorScreen(
    track: TrackEntity,
    initialRawLyrics: String,
    isPlaying: Boolean,
    durationMs: Long,
    positionMsFlow: StateFlow<Long>,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onFetchDraftOnline: (onLoaded: (String?) -> Unit) -> Unit,
    onSave: (String) -> Unit
) {
    val pal = LocalOxPalette.current
    val basePosMs by positionMsFlow.collectAsState()
    var smoothPosMs by remember { mutableLongStateOf(basePosMs) }

    LaunchedEffect(basePosMs, isPlaying) {
        smoothPosMs = basePosMs
        if (!isPlaying) return@LaunchedEffect
        val startWall = System.currentTimeMillis()
        while (true) {
            delay(32L)
            val next = basePosMs + (System.currentTimeMillis() - startWall)
            smoothPosMs = if (durationMs > 0L) next.coerceAtMost(durationMs) else next
        }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Текст, 1 = Тайминги
    var rawText by remember(track.id, initialRawLyrics) { mutableStateOf(initialRawLyrics) }
    val syncLines = remember(track.id) {
        mutableStateListOf<EditableLyricLine>().apply {
            addAll(parseRawToEditable(initialRawLyrics))
        }
    }
    var activeCursor by remember { mutableIntStateOf(0) }
    var fetchingDraft by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    fun switchTab(target: Int) {
        if (target == activeTab) return
        if (target == 1) {
            val parsed = parseRawToEditable(rawText)
            syncLines.clear()
            syncLines.addAll(parsed)
            activeCursor = activeCursor.coerceIn(0, (syncLines.size - 1).coerceAtLeast(0))
        } else {
            rawText = serializeEditableToLrc(syncLines)
        }
        activeTab = target
    }

    fun stampCurrentLine() {
        if (syncLines.isEmpty()) return
        val idx = activeCursor.coerceIn(0, syncLines.lastIndex)
        syncLines[idx] = syncLines[idx].copy(timeMs = smoothPosMs)
        if (idx < syncLines.lastIndex) {
            activeCursor = idx + 1
        }
    }

    fun shiftAll(deltaMs: Long) {
        for (i in syncLines.indices) {
            val t = syncLines[i].timeMs ?: continue
            syncLines[i] = syncLines[i].copy(timeMs = (t + deltaMs).coerceAtLeast(0L))
        }
    }

    LaunchedEffect(activeCursor, activeTab) {
        if (activeTab == 1 && syncLines.isNotEmpty()) {
            listState.animateScrollToItem((activeCursor - 2).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = "Редактор текста",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = pal.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = "${track.title} · ${track.artist}",
                    style = MaterialTheme.typography.bodySmall,
                    color = pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TactileBox(
                onClick = {
                    val out = if (activeTab == 1) serializeEditableToLrc(syncLines) else rawText
                    onSave(out.trim())
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(pal.accent)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("Сохранить", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.onAccent)
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(pal.surface)
                .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Текст", "Тайминги").forEachIndexed { idx, label ->
                val selected = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) pal.surfaceElevated else Color.Transparent)
                        .clickable { switchTab(idx) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) pal.accent else pal.textSecondary
                    )
                }
            }
        }

        if (activeTab == 0) {
            // Raw text / .lrc tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorChip(
                    label = if (fetchingDraft) "Загрузка…" else "Из LRCLIB",
                    icon = Icons.Default.CloudDownload,
                    enabled = !fetchingDraft,
                    onClick = {
                        fetchingDraft = true
                        onFetchDraftOnline { loaded ->
                            fetchingDraft = false
                            if (!loaded.isNullOrBlank()) {
                                rawText = loaded
                            }
                        }
                    }
                )
                EditorChip(
                    label = "Убрать тайминги",
                    icon = Icons.Default.Timer,
                    onClick = {
                        rawText = rawText.lineSequence()
                            .map { SmartSearchEngine.stripLyricTags(it) }
                            .filter { it.isNotBlank() }
                            .joinToString("\n")
                    }
                )
                EditorChip(
                    label = "Очистить",
                    icon = Icons.Default.DeleteOutline,
                    onClick = { rawText = "" }
                )
            }

            if (fetchingDraft) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = pal.accent, strokeWidth = 2.dp)
                }
            }

            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                placeholder = {
                    Text(
                        "Вставьте текст песни или строки формата\n[00:12.50] Первая строка...",
                        color = pal.textMuted
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = pal.textPrimary,
                    unfocusedTextColor = pal.textPrimary,
                    focusedContainerColor = pal.surface,
                    unfocusedContainerColor = pal.surface,
                    focusedBorderColor = pal.accent,
                    unfocusedBorderColor = pal.hairline,
                    cursorColor = pal.accent
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = OxMonoFont,
                    lineHeight = 22.sp
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(14.dp))
        } else {
            // Live tap-to-sync timing studio
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TactileBox(
                        onClick = { onSeek((smoothPosMs - 3_000L).coerceAtLeast(0L)) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Default.Replay5, null, tint = pal.textPrimary, modifier = Modifier.size(16.dp))
                            Text("-3с", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textPrimary)
                        }
                    }

                    TactileBox(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(pal.accent)
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Играть",
                            tint = pal.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    TactileBox(
                        onClick = { onSeek((smoothPosMs + 3_000L).coerceAtMost(durationMs.coerceAtLeast(smoothPosMs + 3_000L))) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("+3с", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textPrimary)
                            Icon(Icons.Default.Forward5, null, tint = pal.textPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Text(
                    text = formatLrcStamp(smoothPosMs),
                    fontFamily = OxMonoFont,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pal.accent
                )
            }

            // Global shift row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Сдвиг всех:", fontSize = 11.sp, color = pal.textMuted, modifier = Modifier.weight(1f))
                NudgeChip("−0.5с") { shiftAll(-500L) }
                NudgeChip("+0.5с") { shiftAll(500L) }
            }

            if (syncLines.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Сначала добавьте текст на вкладке «Текст».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pal.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(syncLines, key = { idx, line -> "${idx}_${line.text.hashCode()}" }) { idx, line ->
                        val isCursor = idx == activeCursor
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isCursor) pal.accent.copy(alpha = 0.14f) else pal.surface)
                                .border(
                                    1.dp,
                                    if (isCursor) pal.accent.copy(alpha = 0.65f) else pal.hairline,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    activeCursor = idx
                                    line.timeMs?.let { onSeek(it) }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = line.timeMs?.let { "[${formatLrcStamp(it)}]" } ?: "[--:--.--]",
                                    fontFamily = OxMonoFont,
                                    fontSize = 11.sp,
                                    color = if (line.timeMs != null) pal.accent else pal.textMuted
                                )
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isCursor) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = pal.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (isCursor) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Подстройка:", fontSize = 11.sp, color = pal.textSecondary)
                                    NudgeChip("−0.2с") {
                                        val cur = line.timeMs ?: smoothPosMs
                                        syncLines[idx] = line.copy(timeMs = (cur - 200L).coerceAtLeast(0L))
                                    }
                                    NudgeChip("+0.2с") {
                                        val cur = line.timeMs ?: smoothPosMs
                                        syncLines[idx] = line.copy(timeMs = cur + 200L)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Big stamp CTA
            TactileBox(
                onClick = { stampCurrentLine() },
                pressedScale = 0.96f,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (syncLines.isNotEmpty()) pal.accent else pal.surfaceElevated)
            ) {
                Text(
                    text = "Поставить метку  ${formatLrcStamp(smoothPosMs)}",
                    fontFamily = OxMonoFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (syncLines.isNotEmpty()) pal.onAccent else pal.textMuted
                )
            }
        }
    }
}

@Composable
private fun EditorChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val pal = LocalOxPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pal.surface)
            .border(1.dp, pal.hairline, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, tint = if (enabled) pal.accent else pal.textMuted, modifier = Modifier.size(14.dp))
        Text(label, fontSize = 11.sp, color = if (enabled) pal.textPrimary else pal.textMuted)
    }
}

@Composable
private fun NudgeChip(label: String, onClick: () -> Unit) {
    val pal = LocalOxPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(pal.surfaceElevated)
            .border(1.dp, pal.hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textPrimary)
    }
}
