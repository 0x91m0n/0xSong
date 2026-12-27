package xyz.x91m0n.oxsong

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.data.prefs.ControlsAnimStyle
import xyz.x91m0n.oxsong.data.prefs.CoverSwitchStyle
import xyz.x91m0n.oxsong.data.prefs.HomeSwipeStyle
import xyz.x91m0n.oxsong.data.prefs.PlayerOpenStyle

class SettingsSerializationTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test
    fun decodesLegacySettingsWithoutNewFieldsUsingDefaults() {
        val legacyJson = """
            {
              "themeId": "NOTHING_MONO",
              "crossfadeSec": 4,
              "devModeEnabled": true
            }
        """.trimIndent()

        val decoded = json.decodeFromString<AppSettings>(legacyJson)
        assertEquals(4, decoded.crossfadeSec)
        assertEquals(true, decoded.devModeEnabled)
        assertEquals(PlayerOpenStyle.SHEET_SPRING, decoded.playerOpenStyle)
        assertEquals(CoverSwitchStyle.CUBIC_GLIDE, decoded.coverSwitchStyle)
        assertEquals(HomeSwipeStyle.FULL_STAGE_PAGER, decoded.homeSwipeStyle)
        assertEquals(ControlsAnimStyle.SLIDE_MORPH, decoded.controlsAnimStyle)
        assertEquals(1.0f, decoded.animSpeedScale, 0.001f)
        assertEquals(false, decoded.promptCacheCompileOnLaunch)
    }

    @Test
    fun roundTripsAllAnimationAndCacheSettings() {
        val original = AppSettings(
            playerOpenStyle = PlayerOpenStyle.SHARED_COVER_FLIGHT,
            coverSwitchStyle = CoverSwitchStyle.SCALE_CROSSFADE,
            homeSwipeStyle = HomeSwipeStyle.MAGNETIC_SNAP,
            controlsAnimStyle = ControlsAnimStyle.CRISP_MINIMAL,
            animSpeedScale = 1.6f,
            promptCacheCompileOnLaunch = true
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<AppSettings>(encoded)
        assertEquals(original, decoded)
    }
}
