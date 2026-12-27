package xyz.x91m0n.oxsong.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import xyz.x91m0n.oxsong.data.prefs.AppThemeId

data class OxThemePalette(
    val id: AppThemeId,
    val nameRu: String,
    val subtitleRu: String,
    val badgeRu: String?,
    val isLight: Boolean,
    val isNewYear: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val secondary: Color,
    val danger: Color,
    val snowColor: Color
)

val OX_THEMES: List<OxThemePalette> = listOf(
    OxThemePalette(
        id = AppThemeId.NEW_YEAR_GARLAND,
        nameRu = "Новогодняя сказка",
        subtitleRu = "Сапфировая ночь, еловая гирлянда и шапка снега",
        badgeRu = "НОВЫЙ ГОД",
        isLight = false,
        isNewYear = true,
        background = Color(0xFF070F17),
        surface = Color(0xFF0F1B28),
        surfaceElevated = Color(0xFF162637),
        surfaceSubtle = Color(0xFF122030),
        hairline = Color(0xFFCFE6FA).copy(alpha = 0.14f),
        textPrimary = Color(0xFFF3F8FF),
        textSecondary = Color(0xFFADC4D9),
        textMuted = Color(0xFF6F8AA3),
        accent = Color(0xFFF5C97B),
        onAccent = Color(0xFF1A1308),
        secondary = Color(0xFF7FD4F0),
        danger = Color(0xFFFF6B7B),
        snowColor = Color(0xFFF3F8FF)
    ),
    OxThemePalette(
        id = AppThemeId.NEW_YEAR_MIDNIGHT,
        nameRu = "Полночь в лесу",
        subtitleRu = "Тёмная хвоя, тёплое шампань и мягкий снег",
        badgeRu = "НОВЫЙ ГОД",
        isLight = false,
        isNewYear = true,
        background = Color(0xFF0A100E),
        surface = Color(0xFF121C19),
        surfaceElevated = Color(0xFF1A2823),
        surfaceSubtle = Color(0xFF16221E),
        hairline = Color(0xFFE7DFCF).copy(alpha = 0.11f),
        textPrimary = Color(0xFFF3EFE6),
        textSecondary = Color(0xFFB4BEB9),
        textMuted = Color(0xFF7D8C85),
        accent = Color(0xFFE6C58B),
        onAccent = Color(0xFF19140B),
        secondary = Color(0xFF83C5B0),
        danger = Color(0xFFE37878),
        snowColor = Color(0xFFF5F1E6)
    ),
    OxThemePalette(
        id = AppThemeId.NEW_YEAR_HEARTH,
        nameRu = "У камина",
        subtitleRu = "Глубокий бордовый, латунь и зимний уют",
        badgeRu = "НОВЫЙ ГОД",
        isLight = false,
        isNewYear = true,
        background = Color(0xFF120B0C),
        surface = Color(0xFF1C1113),
        surfaceElevated = Color(0xFF28181B),
        surfaceSubtle = Color(0xFF221417),
        hairline = Color(0xFFF3E4DA).copy(alpha = 0.11f),
        textPrimary = Color(0xFFF5ECE6),
        textSecondary = Color(0xFFC7B2A8),
        textMuted = Color(0xFF8E776E),
        accent = Color(0xFFE8B77D),
        onAccent = Color(0xFF1F120A),
        secondary = Color(0xFFD98E8E),
        danger = Color(0xFFFF7A7A),
        snowColor = Color(0xFFFFF4E6)
    ),
    OxThemePalette(
        id = AppThemeId.FROST_DAWN,
        nameRu = "Морозное утро",
        subtitleRu = "Светлая снежная тема с хвойно-синим акцентом",
        badgeRu = "СВЕТЛАЯ · НГ",
        isLight = true,
        isNewYear = true,
        background = Color(0xFFF3F6F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE9EFF5),
        surfaceSubtle = Color(0xFFEAF0F5),
        hairline = Color(0xFF16222E).copy(alpha = 0.10f),
        textPrimary = Color(0xFF111922),
        textSecondary = Color(0xFF475769),
        textMuted = Color(0xFF6B7C8F),
        accent = Color(0xFF1E4E68),
        onAccent = Color(0xFFF8FAFC),
        secondary = Color(0xFF2A7A68),
        danger = Color(0xFFC44242),
        snowColor = Color(0xFF8BA7BF)
    ),
    OxThemePalette(
        id = AppThemeId.NOTHING_MONO,
        nameRu = "Nothing Mono",
        subtitleRu = "Графит, белый контраст и красный индикатор",
        badgeRu = null,
        isLight = false,
        isNewYear = false,
        background = Color(0xFF0A0A0B),
        surface = Color(0xFF131315),
        surfaceElevated = Color(0xFF1D1D20),
        surfaceSubtle = Color(0xFF18181B),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.10f),
        textPrimary = Color(0xFFF5F5F7),
        textSecondary = Color(0xFFA8A8B0),
        textMuted = Color(0xFF707078),
        accent = Color(0xFFFFFFFF),
        onAccent = Color(0xFF0A0A0B),
        secondary = Color(0xFFFF3B30),
        danger = Color(0xFFFF5247),
        snowColor = Color(0xFFFFFFFF)
    ),
    OxThemePalette(
        id = AppThemeId.BRAUN_STUDIO,
        nameRu = "Braun Studio",
        subtitleRu = "Тёплый аналоговый графит и сигнальный оранжевый",
        badgeRu = null,
        isLight = false,
        isNewYear = false,
        background = Color(0xFF141312),
        surface = Color(0xFF1D1C1A),
        surfaceElevated = Color(0xFF272522),
        surfaceSubtle = Color(0xFF211F1D),
        hairline = Color(0xFFF0EBE3).copy(alpha = 0.10f),
        textPrimary = Color(0xFFF0ECE6),
        textSecondary = Color(0xFFB3ACA1),
        textMuted = Color(0xFF7E786E),
        accent = Color(0xFFE86A33),
        onAccent = Color(0xFF140B06),
        secondary = Color(0xFFD6B98C),
        danger = Color(0xFFE05A4E),
        snowColor = Color(0xFFF5EFE6)
    ),
    OxThemePalette(
        id = AppThemeId.VINYL_AMBER,
        nameRu = "Винил и янтарь",
        subtitleRu = "Тёплая ламповая сцена в духе Hi-Fi ресивера",
        badgeRu = null,
        isLight = false,
        isNewYear = false,
        background = Color(0xFF100E0C),
        surface = Color(0xFF1A1612),
        surfaceElevated = Color(0xFF251F19),
        surfaceSubtle = Color(0xFF1F1A15),
        hairline = Color(0xFFF5DEC0).copy(alpha = 0.11f),
        textPrimary = Color(0xFFF5EDE2),
        textSecondary = Color(0xFFC0B09D),
        textMuted = Color(0xFF877867),
        accent = Color(0xFFE3A456),
        onAccent = Color(0xFF1A1106),
        secondary = Color(0xFF8FB89E),
        danger = Color(0xFFE36B6B),
        snowColor = Color(0xFFFFF0D8)
    ),
    OxThemePalette(
        id = AppThemeId.OLED_OBSIDIAN,
        nameRu = "OLED Обсидиан",
        subtitleRu = "Абсолютный чёрный с ледяным голубым акцентом",
        badgeRu = "AMOLED",
        isLight = false,
        isNewYear = false,
        background = Color(0xFF000000),
        surface = Color(0xFF0C0D10),
        surfaceElevated = Color(0xFF15181E),
        surfaceSubtle = Color(0xFF101318),
        hairline = Color(0xFFE2EBF5).copy(alpha = 0.10f),
        textPrimary = Color(0xFFF2F5F9),
        textSecondary = Color(0xFFA0AAB6),
        textMuted = Color(0xFF66707D),
        accent = Color(0xFF8CD3EE),
        onAccent = Color(0xFF06151C),
        secondary = Color(0xFF6EE7B7),
        danger = Color(0xFFF07178),
        snowColor = Color(0xFFDCEFF7)
    ),
    OxThemePalette(
        id = AppThemeId.CYBER_PHOSPHOR,
        nameRu = "Фосфор",
        subtitleRu = "Тёмный осциллограф с мягким мятно-лаймовым лучом",
        badgeRu = "DSP",
        isLight = false,
        isNewYear = false,
        background = Color(0xFF090D0B),
        surface = Color(0xFF101714),
        surfaceElevated = Color(0xFF17221D),
        surfaceSubtle = Color(0xFF131C18),
        hairline = Color(0xFFCFFFE5).copy(alpha = 0.10f),
        textPrimary = Color(0xFFEDF7F1),
        textSecondary = Color(0xFF9EB5A8),
        textMuted = Color(0xFF687E71),
        accent = Color(0xFF7BE8A6),
        onAccent = Color(0xFF071A10),
        secondary = Color(0xFFBDE897),
        danger = Color(0xFFF07178),
        snowColor = Color(0xFFD9F7E5)
    ),
    OxThemePalette(
        id = AppThemeId.KYOTO_INK,
        nameRu = "Киото Инк",
        subtitleRu = "Сливово-синий индиго и нежный цвет сакуры",
        badgeRu = null,
        isLight = false,
        isNewYear = false,
        background = Color(0xFF0E1019),
        surface = Color(0xFF161A28),
        surfaceElevated = Color(0xFF20263A),
        surfaceSubtle = Color(0xFF1B2031),
        hairline = Color(0xFFEAE8F5).copy(alpha = 0.11f),
        textPrimary = Color(0xFFF2F0F8),
        textSecondary = Color(0xFFB0ADC4),
        textMuted = Color(0xFF77748C),
        accent = Color(0xFFE8B4C4),
        onAccent = Color(0xFF221017),
        secondary = Color(0xFF9AC5E8),
        danger = Color(0xFFEC7A88),
        snowColor = Color(0xFFF5E6EE)
    )
)

fun paletteFor(id: AppThemeId): OxThemePalette =
    OX_THEMES.firstOrNull { it.id == id } ?: OX_THEMES.first()

val DefaultPeachAccent = Color(0xFFE6C58B)

val LocalOxPalette = staticCompositionLocalOf { OX_THEMES.first() }

@Composable
fun OxSongTheme(
    palette: OxThemePalette,
    accentOverride: Color? = null,
    content: @Composable () -> Unit
) {
    val activeAccent = accentOverride ?: palette.accent
    val activeOnAccent = if (accentOverride != null) {
        val lum = 0.2126f * accentOverride.red + 0.7152f * accentOverride.green + 0.0722f * accentOverride.blue
        if (lum > 0.55f) Color(0xFF121214) else Color(0xFFF8F8FA)
    } else palette.onAccent

    val resolvedPalette = palette.copy(accent = activeAccent, onAccent = activeOnAccent)

    val scheme = if (resolvedPalette.isLight) {
        lightColorScheme(
            primary = resolvedPalette.accent,
            onPrimary = resolvedPalette.onAccent,
            secondary = resolvedPalette.secondary,
            onSecondary = Color(0xFFFFFFFF),
            background = resolvedPalette.background,
            onBackground = resolvedPalette.textPrimary,
            surface = resolvedPalette.surface,
            onSurface = resolvedPalette.textPrimary,
            surfaceVariant = resolvedPalette.surfaceElevated,
            onSurfaceVariant = resolvedPalette.textSecondary,
            outline = resolvedPalette.hairline,
            error = resolvedPalette.danger
        )
    } else {
        darkColorScheme(
            primary = resolvedPalette.accent,
            onPrimary = resolvedPalette.onAccent,
            secondary = resolvedPalette.secondary,
            onSecondary = Color(0xFF061A13),
            background = resolvedPalette.background,
            onBackground = resolvedPalette.textPrimary,
            surface = resolvedPalette.surface,
            onSurface = resolvedPalette.textPrimary,
            surfaceVariant = resolvedPalette.surfaceElevated,
            onSurfaceVariant = resolvedPalette.textSecondary,
            outline = resolvedPalette.hairline,
            error = resolvedPalette.danger
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = OxTypography
    ) {
        CompositionLocalProvider(
            LocalOxPalette provides resolvedPalette,
            LocalContentColor provides resolvedPalette.textPrimary
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = resolvedPalette.background,
                contentColor = resolvedPalette.textPrimary,
                content = content
            )
        }
    }
}
