package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.data.prefs.ControlsAnimStyle
import xyz.x91m0n.oxsong.data.prefs.CoverSwitchStyle
import xyz.x91m0n.oxsong.data.prefs.HomeSwipeStyle
import xyz.x91m0n.oxsong.data.prefs.PlayerOpenStyle
import xyz.x91m0n.oxsong.ui.components.MotionPresets

class MotionPresetsTest {

    @Test
    fun scalesDurationWithinSafeBounds() {
        assertEquals(200, MotionPresets.scaledMs(200, 1.0f))
        assertEquals(100, MotionPresets.scaledMs(200, 0.2f)) // clamped to 0.5x
        assertEquals(400, MotionPresets.scaledMs(200, 3.0f)) // clamped to 2.0x
        assertTrue(MotionPresets.scaledMs(0, 1.0f) >= 1)
    }

    @Test
    fun scalesStiffnessInverselyToSpeedScale() {
        val base = 400f
        val faster = MotionPresets.scaledStiffness(base, 0.7f)
        val slower = MotionPresets.scaledStiffness(base, 1.5f)
        assertTrue(faster > base)
        assertTrue(slower < base)
    }

    @Test
    fun formatsSelectedConfigWithAllEnums() {
        val settings = AppSettings(
            playerOpenStyle = PlayerOpenStyle.DEPTH_DECK,
            coverSwitchStyle = CoverSwitchStyle.COVER_FLOW_3D,
            homeSwipeStyle = HomeSwipeStyle.DRAG_TILT_CARD,
            controlsAnimStyle = ControlsAnimStyle.BOUNCY_TACTILE,
            animSpeedScale = 1.3f
        )
        val formatted = MotionPresets.formatSelectedConfig(settings)
        assertTrue(formatted.contains("DEPTH_DECK"))
        assertTrue(formatted.contains("COVER_FLOW_3D"))
        assertTrue(formatted.contains("DRAG_TILT_CARD"))
        assertTrue(formatted.contains("BOUNCY_TACTILE"))
        assertTrue(formatted.contains("1.3x"))
    }
}
