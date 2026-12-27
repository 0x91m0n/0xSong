package xyz.x91m0n.oxsong.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.PlaylistEntity
import xyz.x91m0n.oxsong.data.db.PlaylistTrackCrossRef
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.p2p.DiscoveredPeer
import xyz.x91m0n.oxsong.data.p2p.P2pTransferManager
import xyz.x91m0n.oxsong.data.p2p.P2pUiState
import xyz.x91m0n.oxsong.data.p2p.WifiDirectController
import xyz.x91m0n.oxsong.data.p2p.WifiDirectState
import xyz.x91m0n.oxsong.playback.sync.SyncPlayRole
import xyz.x91m0n.oxsong.playback.sync.SyncPlayUiState
import xyz.x91m0n.oxsong.ui.components.formatBytes
import xyz.x91m0n.oxsong.ui.components.formatTrackCount
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

private enum class P2pTab(val label: String) {
    TRANSFER("Передача"),
    SYNC_PLAY("SyncPlay")
}

@Composable
fun P2pSyncScreen(
    p2pState: P2pUiState,
    discoveredPeers: List<DiscoveredPeer>,
    wifiDirectState: WifiDirectState,
    syncState: SyncPlayUiState,
    playlists: List<PlaylistEntity>,
    crossRefs: List<PlaylistTrackCrossRef>,
    allTracks: List<TrackEntity>,
    onBack: () -> Unit,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onWifiDirectDiscover: () -> Unit,
    onWifiDirectCreateGroup: () -> Unit,
    onWifiDirectConnect: (String) -> Unit,
    onStageTracks: (List<TrackEntity>, String?) -> Unit,
    onStopSharing: () -> Unit,
    onReceiveFromPeer: (String, Int) -> Unit,
    onStartSyncHost: () -> Unit,
    onJoinSyncHost: (String, Int) -> Unit,
    onStopSync: () -> Unit,
    onAudioOffsetChanged: (Long) -> Unit,
    onAutoSaveChanged: (Boolean) -> Unit,
    onSaveCurrentRemoteTrack: () -> Unit
) {
    val pal = LocalOxPalette.current
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(if (syncState.role != SyncPlayRole.IDLE) 1 else 0) }
    var manualHostText by remember(p2pState.hostIp, wifiDirectState.groupOwnerIp) {
        mutableStateOf(
            wifiDirectState.groupOwnerIp?.let { "$it:${P2pTransferManager.DEFAULT_PORT}" } ?: ""
        )
    }
    var showPlaylistPicker by remember { mutableStateOf(false) }

    val wifiPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        if (res.values.any { it }) {
            onWifiDirectDiscover()
        } else {
            Toast.makeText(context, "Разрешение нужно для поиска Wi-Fi Direct", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        onStartDiscovery()
    }
    DisposableEffect(Unit) {
        onDispose { onStopDiscovery() }
    }

    fun copyAddress(addr: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText("0xSong Address", addr))
        Toast.makeText(context, "Скопировано: $addr", Toast.LENGTH_SHORT).show()
    }

    fun parseHostPort(input: String): Pair<String, Int>? {
        val clean = input.trim().removePrefix("http://").removePrefix("ws://").substringBefore('/')
        if (clean.isBlank()) return null
        val ip = clean.substringBefore(':').trim()
        val port = if (':' in clean) {
            clean.substringAfter(':').trim().toIntOrNull() ?: return null
        } else {
            P2pTransferManager.DEFAULT_PORT
        }
        return if (ip.isNotBlank() && port in 1..65_535) ip to port else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Wi-Fi и SyncPlay", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                Text("Прямая передача и синхрон без интернета", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
            }
            IconButton(onClick = { onStartDiscovery() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Обновить", tint = pal.textSecondary)
            }
        }

        // Segmented tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pal.surface)
                .border(1.dp, pal.hairline, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            P2pTab.entries.forEachIndexed { idx, tab ->
                val selected = activeTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) pal.accent else pal.surface)
                        .clickable { activeTab = idx }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) pal.onAccent else pal.textSecondary
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 156.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeTab == 0) {
                // SEND CARD
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Upload, contentDescription = null, tint = pal.accent, modifier = Modifier.size(18.dp))
                            Text("Отправить", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
                        }

                        if (p2pState.stagedCount > 0 && p2pState.isHosting) {
                            val addr = "${p2pState.hostIp ?: "—"}:${p2pState.hostPort}"
                            Text(
                                text = buildString {
                                    if (!p2pState.stagedPlaylistName.isNullOrBlank()) {
                                        append("Плейлист «${p2pState.stagedPlaylistName}» · ")
                                    }
                                    append(formatTrackCount(p2pState.stagedCount))
                                    append(" готовы к передаче вместе с LRC")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = pal.textSecondary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.surfaceElevated)
                                    .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .clickable { copyAddress(addr) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(addr, fontFamily = OxMonoFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.accent)
                                Icon(Icons.Default.ContentCopy, contentDescription = "Копировать", tint = pal.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionChip("Сменить плейлист", false, Modifier.weight(1f)) { showPlaylistPicker = true }
                                ActionChip("Остановить", false, Modifier.weight(1f), Icons.Default.Stop, pal.danger) { onStopSharing() }
                            }
                        } else {
                            Text(
                                text = "Выберите плейлист или отправьте все треки библиотеки. Встроенные тексты LRC передаются вместе с файлами.",
                                style = MaterialTheme.typography.bodySmall,
                                color = pal.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionChip("Плейлист", true, Modifier.weight(1f)) { showPlaylistPicker = true }
                                ActionChip("Вся медиатека", false, Modifier.weight(1f)) {
                                    if (allTracks.isNotEmpty()) onStageTracks(allTracks, null)
                                }
                            }
                        }
                    }
                }

                // RECEIVE PROGRESS
                if (p2pState.transferInProgress || !p2pState.lastSummary.isNullOrBlank() || !p2pState.errorMessage.isNullOrBlank()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(pal.surface)
                                .border(1.dp, if (p2pState.errorMessage != null) pal.danger.copy(alpha = 0.5f) else pal.accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (p2pState.transferInProgress) {
                                Text(
                                    text = "${p2pState.transferDone} / ${p2pState.transferTotal} · ${p2pState.transferLabel}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = pal.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val frac = if (p2pState.transferTotal > 0) {
                                    (p2pState.transferDone.toFloat() / p2pState.transferTotal.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                    color = pal.accent,
                                    trackColor = pal.surfaceElevated
                                )
                                if (p2pState.transferTotalBytes > 0L) {
                                    Text(
                                        text = "${formatBytes(p2pState.transferCurrentBytes)} / ${formatBytes(p2pState.transferTotalBytes)}",
                                        fontFamily = OxMonoFont,
                                        fontSize = 11.sp,
                                        color = pal.textMuted
                                    )
                                }
                            } else if (!p2pState.errorMessage.isNullOrBlank()) {
                                Text(p2pState.errorMessage, style = MaterialTheme.typography.bodySmall, color = pal.danger)
                            } else if (!p2pState.lastSummary.isNullOrBlank()) {
                                Text(p2pState.lastSummary, style = MaterialTheme.typography.bodySmall, color = pal.textPrimary)
                            }
                        }
                    }
                }

                // RECEIVE MANUAL / DISCOVERED
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = pal.accent, modifier = Modifier.size(18.dp))
                            Text("Принять", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
                        }
                        OutlinedTextField(
                            value = manualHostText,
                            onValueChange = { manualHostText = it },
                            label = { Text("IP:Порт отправителя", fontSize = 12.sp) },
                            placeholder = { Text("192.168.1.42:45880", fontFamily = OxMonoFont, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ActionChip("Забрать треки по адресу", true, Modifier.fillMaxWidth()) {
                            val parsed = parseHostPort(manualHostText)
                            if (parsed == null) {
                                Toast.makeText(context, "Введите адрес в формате IP:порт", Toast.LENGTH_SHORT).show()
                            } else {
                                onReceiveFromPeer(parsed.first, parsed.second)
                            }
                        }
                    }
                }
            } else {
                // SYNCPLAY TAB
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Sync, contentDescription = null, tint = pal.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = when (syncState.role) {
                                    SyncPlayRole.HOST -> "Вы хост SyncPlay"
                                    SyncPlayRole.GUEST -> "Подключено как гость"
                                    SyncPlayRole.IDLE -> "Сессия SyncPlay"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = pal.textPrimary
                            )
                        }
                        Text(syncState.statusMessage, style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)

                        if (syncState.role == SyncPlayRole.HOST) {
                            val addr = "${syncState.hostIp ?: "—"}:${syncState.hostPort}"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.surfaceElevated)
                                    .border(1.dp, pal.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .clickable { copyAddress(addr) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(addr, fontFamily = OxMonoFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.accent)
                                Text("Гостей: ${syncState.connectedPeersCount}", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textSecondary)
                            }
                            ActionChip("Остановить SyncPlay", false, Modifier.fillMaxWidth(), Icons.Default.Stop, pal.danger) { onStopSync() }
                        } else if (syncState.role == SyncPlayRole.GUEST) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SyncStatChip("RTT", "${syncState.rttMs} мс", Modifier.weight(1f))
                                SyncStatChip("Дрейф", "${syncState.lastDriftMs} мс", Modifier.weight(1f))
                                SyncStatChip("Скорость", String.format(java.util.Locale.US, "%.3fx", syncState.appliedSpeedMultiplier), Modifier.weight(1f))
                            }
                            if (syncState.isStreamingFromHost && syncState.activeRemoteTrack != null) {
                                val dto = syncState.activeRemoteTrack
                                val alreadySaved = dto.token in syncState.savedTrackTokens
                                ActionChip(
                                    label = when {
                                        alreadySaved -> "Сохранено в Music/0xSong"
                                        syncState.savingTrackInProgress -> "Сохранение…"
                                        else -> "Сохранить «${dto.title}» в библиотеку"
                                    },
                                    primary = !alreadySaved,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (!alreadySaved && !syncState.savingTrackInProgress) onSaveCurrentRemoteTrack()
                                }
                            }
                            ActionChip("Отключиться", false, Modifier.fillMaxWidth(), Icons.Default.Stop, pal.danger) { onStopSync() }
                        } else {
                            ActionChip("Стать хостом", true, Modifier.fillMaxWidth()) { onStartSyncHost() }
                            OutlinedTextField(
                                value = manualHostText,
                                onValueChange = { manualHostText = it },
                                label = { Text("IP:Порт хоста", fontSize = 12.sp) },
                                placeholder = { Text("192.168.1.42:45880", fontFamily = OxMonoFont, fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            ActionChip("Подключиться к хосту", false, Modifier.fillMaxWidth()) {
                                val parsed = parseHostPort(manualHostText)
                                if (parsed == null) {
                                    Toast.makeText(context, "Введите адрес в формате IP:порт", Toast.LENGTH_SHORT).show()
                                } else {
                                    onJoinSyncHost(parsed.first, parsed.second)
                                }
                            }
                        }

                        if (!syncState.errorMessage.isNullOrBlank()) {
                            Text(syncState.errorMessage, style = MaterialTheme.typography.bodySmall, color = pal.danger)
                        }
                    }
                }

                // AUDIO OFFSET & AUTO-SAVE
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Компенсация задержки", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
                            Text(
                                text = "${if (syncState.audioOffsetMs >= 0) "+" else ""}${syncState.audioOffsetMs} мс",
                                fontFamily = OxMonoFont,
                                fontSize = 12.sp,
                                color = pal.accent,
                                modifier = Modifier.clickable { onAudioOffsetChanged(0L) }
                            )
                        }
                        Slider(
                            value = syncState.audioOffsetMs.toFloat(),
                            onValueChange = { onAudioOffsetChanged(it.toLong()) },
                            valueRange = -300f..300f,
                            colors = SliderDefaults.colors(
                                thumbColor = pal.accent,
                                activeTrackColor = pal.accent,
                                inactiveTrackColor = pal.surfaceElevated
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Автосохранение стрима", style = MaterialTheme.typography.bodyMedium, color = pal.textPrimary)
                                Text("Сохранять новые треки хоста в Music/0xSong", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                            }
                            Switch(
                                checked = syncState.autoSaveStreamedTracks,
                                onCheckedChange = onAutoSaveChanged,
                                colors = SwitchDefaults.colors(checkedThumbColor = pal.onAccent, checkedTrackColor = pal.accent)
                            )
                        }
                    }
                }
            }

            // DISCOVERED LAN PEERS (shared across both tabs)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Wifi, contentDescription = null, tint = pal.textSecondary, modifier = Modifier.size(16.dp))
                    Text("Устройства в сети Wi-Fi (${discoveredPeers.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
                }
            }

            if (discoveredPeers.isEmpty()) {
                item {
                    Text(
                        text = "Откройте «Wi-Fi и SyncPlay» на втором телефоне в той же сети или введите IP:Порт вручную.",
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textMuted
                    )
                }
            } else {
                items(discoveredPeers, key = { it.serviceName }) { peer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(14.dp))
                            .clickable {
                                if (activeTab == 0) onReceiveFromPeer(peer.hostIp, peer.port)
                                else onJoinSyncHost(peer.hostIp, peer.port)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(8.dp).clip(CircleShape).background(pal.accent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer.displayName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = pal.textPrimary)
                            Text("${peer.hostIp}:${peer.port}", fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textSecondary)
                        }
                        Text(
                            text = if (activeTab == 0) "Принять" else "Войти",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pal.accent
                        )
                    }
                }
            }

            // WI-FI DIRECT SECTION (routerless)
            if (wifiDirectState.isSupported) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.hairline, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Radar, contentDescription = null, tint = pal.textSecondary, modifier = Modifier.size(16.dp))
                            Text("Wi-Fi Direct (без роутера)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
                        }
                        Text(wifiDirectState.statusText, style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionChip("Создать группу", false, Modifier.weight(1f)) {
                                wifiPermLauncher.launch(WifiDirectController.requiredPermissions())
                                onWifiDirectCreateGroup()
                            }
                            ActionChip("Найти рядом", false, Modifier.weight(1f)) {
                                wifiPermLauncher.launch(WifiDirectController.requiredPermissions())
                            }
                        }
                        wifiDirectState.peers.forEach { wp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.surfaceElevated)
                                    .clickable { onWifiDirectConnect(wp.deviceAddress) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(wp.deviceName, fontSize = 13.sp, color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(if (wp.isConnected) "В группе" else "Подключить", fontSize = 11.sp, color = pal.accent)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlaylistPicker) {
        val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = pal.surfaceElevated,
            titleContentColor = pal.textPrimary,
            title = { Text("Выберите плейлист") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Плейлистов пока нет.", color = pal.textSecondary)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playlists.forEach { pl ->
                            val plTracks = crossRefs
                                .filter { it.playlistId == pl.id }
                                .sortedBy { it.position }
                                .mapNotNull { trackMap[it.trackId] }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.surface)
                                    .clickable {
                                        if (plTracks.isNotEmpty()) {
                                            onStageTracks(plTracks, pl.name)
                                            showPlaylistPicker = false
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(pl.name, color = pal.textPrimary, fontWeight = FontWeight.Medium)
                                Text(formatTrackCount(plTracks.size), fontFamily = OxMonoFont, fontSize = 11.sp, color = pal.textSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text("Закрыть", color = pal.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ActionChip(
    label: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tintOverride: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit
) {
    val pal = LocalOxPalette.current
    val fg = tintOverride ?: if (primary) pal.onAccent else pal.textPrimary
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary) pal.accent else pal.surfaceElevated)
            .border(1.dp, if (primary) pal.accent else pal.hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SyncStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    val pal = LocalOxPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pal.surfaceElevated)
            .border(1.dp, pal.hairline, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = OxMonoFont, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.accent, maxLines = 1)
        Text(label, fontSize = 10.sp, color = pal.textMuted)
    }
}
