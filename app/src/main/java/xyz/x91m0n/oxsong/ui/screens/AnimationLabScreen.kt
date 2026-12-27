package xyz.x91m0n.oxsong.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.data.prefs.ControlsAnimStyle
import xyz.x91m0n.oxsong.data.prefs.CoverSwitchStyle
import xyz.x91m0n.oxsong.data.prefs.HomeSwipeStyle
import xyz.x91m0n.oxsong.data.prefs.PlayerOpenStyle
import xyz.x91m0n.oxsong.ui.components.AlbumArtThumb
import xyz.x91m0n.oxsong.ui.components.MotionPresets
import xyz.x91m0n.oxsong.ui.components.TactileBox
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette
import xyz.x91m0n.oxsong.ui.theme.OxMonoFont

private val SPEED_OPTIONS = listOf(0.7f to "0.7×", 1.0f to "1.0×", 1.3f to "1.3×", 1.6f to "1.6×")

private val DEMO_COLORS = listOf(
    Color(0xFF1E3A5F) to Color(0xFF4CA1AF),
    Color(0xFF4A2545) to Color(0xFFD67AB1),
    Color(0xFF1B4332) to Color(0xFF74C69D)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnimationLabScreen(
    settings: AppSettings,
    sampleTracks: List<TrackEntity>,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenNowPlayingPreview: () -> Unit
) {
    val pal = LocalOxPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val previewCount = if (sampleTracks.size >= 3) minOf(5, sampleTracks.size) else 3
    val previewPager = rememberPagerState(initialPage = 0, pageCount = { previewCount })
    var previewDirection by remember { mutableIntStateOf(1) }

    fun stepPreview(delta: Int) {
        previewDirection = if (delta >= 0) 1 else -1
        val target = (previewPager.currentPage + delta + previewCount) % previewCount
        scope.launch {
            previewPager.animateScrollToPage(
                target,
                animationSpec = MotionPresets.pagerScrollSpec(settings.coverSwitchStyle, settings.animSpeedScale)
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = pal.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Лаборатория анимаций", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                    Text("Песочница — выбери и скинь конфиг", style = MaterialTheme.typography.bodySmall, color = pal.textSecondary)
                }
                TextButton(
                    onClick = {
                        onUpdateSettings {
                            it.copy(
                                playerOpenStyle = PlayerOpenStyle.SHEET_SPRING,
                                coverSwitchStyle = CoverSwitchStyle.CUBIC_GLIDE,
                                homeSwipeStyle = HomeSwipeStyle.FULL_STAGE_PAGER,
                                controlsAnimStyle = ControlsAnimStyle.SLIDE_MORPH,
                                animSpeedScale = 1.0f
                            )
                        }
                        Toast.makeText(context, "Сброшено на стандартные", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Сброс", fontSize = 12.sp, color = pal.textSecondary)
                }
            }
        }

        // Live Interactive Mini-Preview
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(pal.surface)
                    .border(1.dp, pal.accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ПРЕВЬЮ ОБЛОЖКИ И ТЕКСТА", fontFamily = OxMonoFont, fontSize = 10.sp, color = pal.accent)
                    TactileBox(
                        onClick = onOpenNowPlayingPreview,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.accent.copy(alpha = 0.16f))
                            .border(1.dp, pal.accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.PlayArrow, null, tint = pal.accent, modifier = Modifier.size(14.dp))
                            Text("Проверить в плеере", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = pal.accent)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TactileBox(
                        onClick = { stepPreview(-1) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(pal.surfaceElevated)
                            .border(1.dp, pal.hairline, CircleShape)
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Назад", tint = pal.textPrimary)
                    }

                    HorizontalPager(
                        state = previewPager,
                        beyondViewportPageCount = 2,
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier.weight(1f).height(112.dp)
                    ) { page ->
                        val sample = sampleTracks.getOrNull(page)
                        val signedOffset = (previewPager.currentPage - page) + previewPager.currentPageOffsetFraction
                        val pair = DEMO_COLORS[page % DEMO_COLORS.size]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    MotionPresets.applyCoverTransform(this, settings.coverSwitchStyle, signedOffset)
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(pair.first, pair.second))),
                            contentAlignment = Alignment.Center
                        ) {
                            if (sample != null) {
                                AlbumArtThumb(
                                    uri = sample.albumArtUri,
                                    contentUri = sample.contentUri,
                                    trackId = sample.id,
                                    size = 112.dp,
                                    cornerRadius = 16.dp,
                                    sizePx = 160,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text("Трек ${page + 1}", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    TactileBox(
                        onClick = { stepPreview(1) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(pal.surfaceElevated)
                            .border(1.dp, pal.hairline, CircleShape)
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Далее", tint = pal.textPrimary)
                    }
                }

                val currentSample = sampleTracks.getOrNull(previewPager.currentPage)
                AnimatedContent(
                    targetState = previewPager.currentPage,
                    transitionSpec = {
                        MotionPresets.trackTextTransition(settings.controlsAnimStyle, previewDirection, settings.animSpeedScale)
                    },
                    label = "labPreviewText"
                ) { page ->
                    val s = sampleTracks.getOrNull(page)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = s?.title ?: "Демо трек #${page + 1}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = s?.artist ?: currentSample?.artist ?: "Исполнитель",
                            style = MaterialTheme.typography.bodySmall,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Global Speed Scale
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabSectionTitle("Глобальная скорость (меньше = резче, больше = плавнее)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SPEED_OPTIONS.forEach { (value, label) ->
                        val selected = kotlin.math.abs(settings.animSpeedScale - value) < 0.05f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) pal.accent else pal.surface)
                                .border(1.dp, if (selected) pal.accent else pal.hairline, RoundedCornerShape(12.dp))
                                .clickable { onUpdateSettings { it.copy(animSpeedScale = value) } }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontFamily = OxMonoFont,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) pal.onAccent else pal.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // 1. Player Open Style (7 options)
        item {
            LabSectionTitle("Переход в плеер (${PlayerOpenStyle.entries.size})")
        }
        item {
            OptionCardGroup(
                items = PlayerOpenStyle.entries.map { Triple(it, it.labelRu, it.subtitleRu) },
                selected = settings.playerOpenStyle,
                onSelect = { style -> onUpdateSettings { it.copy(playerOpenStyle = style) } }
            )
        }

        // 2. Cover Switch Style (7 options)
        item {
            LabSectionTitle("Перелистывание треков в плеере (${CoverSwitchStyle.entries.size})")
        }
        item {
            OptionCardGroup(
                items = CoverSwitchStyle.entries.map { Triple(it, it.labelRu, it.subtitleRu) },
                selected = settings.coverSwitchStyle,
                onSelect = { style ->
                    onUpdateSettings { it.copy(coverSwitchStyle = style) }
                    stepPreview(1)
                }
            )
        }

        // 3. Home Swipe Style (5 options)
        item {
            LabSectionTitle("Свайп на главной «Волне» (${HomeSwipeStyle.entries.size})")
        }
        item {
            OptionCardGroup(
                items = HomeSwipeStyle.entries.map { Triple(it, it.labelRu, it.subtitleRu) },
                selected = settings.homeSwipeStyle,
                onSelect = { style -> onUpdateSettings { it.copy(homeSwipeStyle = style) } }
            )
        }

        // 4. Controls Animation Style (4 options)
        item {
            LabSectionTitle("Кнопки и смена названия (${ControlsAnimStyle.entries.size})")
        }
        item {
            OptionCardGroup(
                items = ControlsAnimStyle.entries.map { Triple(it, it.labelRu, it.subtitleRu) },
                selected = settings.controlsAnimStyle,
                onSelect = { style ->
                    onUpdateSettings { it.copy(controlsAnimStyle = style) }
                    stepPreview(1)
                }
            )
        }

        // Copy Config CTA
        item {
            Spacer(Modifier.height(4.dp))
            TactileBox(
                onClick = {
                    val summary = MotionPresets.formatSelectedConfig(settings)
                    clipboard.setText(AnnotatedString(summary))
                    Toast.makeText(context, "Конфиг скопирован — вставьте в чат", Toast.LENGTH_LONG).show()
                },
                pressedScale = 0.96f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.accent)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = pal.onAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Скопировать выбранный конфиг",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = pal.onAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun LabSectionTitle(text: String) {
    val pal = LocalOxPalette.current
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = pal.textSecondary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun <T> OptionCardGroup(
    items: List<Triple<T, String, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val pal = LocalOxPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (value, title, subtitle) ->
            val isSelected = value == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) pal.accent.copy(alpha = 0.14f) else pal.surface)
                    .border(
                        1.dp,
                        if (isSelected) pal.accent.copy(alpha = 0.7f) else pal.hairline,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) pal.accent else pal.textPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = pal.textSecondary
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) pal.accent else pal.surfaceElevated)
                        .border(1.dp, if (isSelected) pal.accent else pal.hairline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(Icons.Default.Check, null, tint = pal.onAccent, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}
