package xyz.x91m0n.oxsong.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.util.lerp
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.data.prefs.ControlsAnimStyle
import xyz.x91m0n.oxsong.data.prefs.CoverSwitchStyle
import xyz.x91m0n.oxsong.data.prefs.PlayerOpenStyle
import java.util.Locale
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/**
 * Centralized motion & transition presets powering the Animation Sandbox (v3.6).
 * Higher [speedScale] means slower/smoother motion (e.g. 1.3x duration); lower means snappier.
 */
object MotionPresets {
    val AppleExpoEasing = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
    val SmoothDecelEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun scaledMs(baseMs: Int, speedScale: Float): Int {
        val clamped = speedScale.coerceIn(0.5f, 2.0f)
        return (baseMs * clamped).roundToInt().coerceAtLeast(1)
    }

    fun scaledStiffness(baseStiffness: Float, speedScale: Float): Float {
        val clamped = speedScale.coerceIn(0.5f, 2.0f)
        return (baseStiffness / clamped).coerceAtLeast(40f)
    }

    fun playerEnterTransition(style: PlayerOpenStyle, speedScale: Float): EnterTransition {
        return when (style) {
            PlayerOpenStyle.SHEET_SPRING -> slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = scaledStiffness(Spring.StiffnessMediumLow, speedScale)
                ),
                initialOffsetY = { it }
            ) + fadeIn(tween(scaledMs(160, speedScale)))

            PlayerOpenStyle.SHEET_IOS_EXPO -> slideInVertically(
                animationSpec = tween(scaledMs(360, speedScale), easing = AppleExpoEasing),
                initialOffsetY = { it }
            )

            PlayerOpenStyle.DEPTH_DECK -> slideInVertically(
                animationSpec = tween(scaledMs(380, speedScale), easing = AppleExpoEasing),
                initialOffsetY = { (it * 0.92f).roundToInt() }
            ) + fadeIn(tween(scaledMs(220, speedScale)))

            PlayerOpenStyle.ZOOM_CENTER -> scaleIn(
                animationSpec = tween(scaledMs(280, speedScale), easing = SmoothDecelEasing),
                initialScale = 0.88f
            ) + fadeIn(tween(scaledMs(200, speedScale)))

            PlayerOpenStyle.SHARED_COVER_FLIGHT -> fadeIn(
                animationSpec = tween(scaledMs(220, speedScale), easing = FastOutSlowInEasing)
            )

            PlayerOpenStyle.MINIMAL_FADE -> fadeIn(
                animationSpec = tween(scaledMs(240, speedScale), easing = FastOutSlowInEasing)
            )

            PlayerOpenStyle.INSTANT_SNAP -> EnterTransition.None
        }
    }

    fun playerExitTransition(style: PlayerOpenStyle, speedScale: Float): ExitTransition {
        return when (style) {
            PlayerOpenStyle.SHEET_SPRING -> slideOutVertically(
                animationSpec = tween(scaledMs(230, speedScale), easing = SmoothDecelEasing),
                targetOffsetY = { it }
            ) + fadeOut(tween(scaledMs(180, speedScale)))

            PlayerOpenStyle.SHEET_IOS_EXPO -> slideOutVertically(
                animationSpec = tween(scaledMs(280, speedScale), easing = AppleExpoEasing),
                targetOffsetY = { it }
            )

            PlayerOpenStyle.DEPTH_DECK -> slideOutVertically(
                animationSpec = tween(scaledMs(300, speedScale), easing = AppleExpoEasing),
                targetOffsetY = { (it * 0.95f).roundToInt() }
            ) + fadeOut(tween(scaledMs(200, speedScale)))

            PlayerOpenStyle.ZOOM_CENTER -> scaleOut(
                animationSpec = tween(scaledMs(220, speedScale), easing = FastOutSlowInEasing),
                targetScale = 0.90f
            ) + fadeOut(tween(scaledMs(170, speedScale)))

            PlayerOpenStyle.SHARED_COVER_FLIGHT -> fadeOut(
                animationSpec = tween(scaledMs(190, speedScale), easing = FastOutSlowInEasing)
            )

            PlayerOpenStyle.MINIMAL_FADE -> fadeOut(
                animationSpec = tween(scaledMs(190, speedScale), easing = FastOutSlowInEasing)
            )

            PlayerOpenStyle.INSTANT_SNAP -> ExitTransition.None
        }
    }

    fun pagerScrollSpec(style: CoverSwitchStyle, speedScale: Float): AnimationSpec<Float> {
        return when (style) {
            CoverSwitchStyle.CUBIC_GLIDE -> tween(scaledMs(340, speedScale), easing = AppleExpoEasing)
            CoverSwitchStyle.SPRING_CAROUSEL -> spring(
                dampingRatio = 0.88f,
                stiffness = scaledStiffness(Spring.StiffnessMediumLow, speedScale)
            )
            CoverSwitchStyle.DEPTH_STACK -> tween(scaledMs(360, speedScale), easing = AppleExpoEasing)
            CoverSwitchStyle.COVER_FLOW_3D -> tween(scaledMs(380, speedScale), easing = SmoothDecelEasing)
            CoverSwitchStyle.SCALE_CROSSFADE -> tween(scaledMs(280, speedScale), easing = FastOutSlowInEasing)
            CoverSwitchStyle.VINYL_SNAP -> tween(scaledMs(180, speedScale), easing = AppleExpoEasing)
            CoverSwitchStyle.PLAYFUL_BOUNCE -> spring(
                dampingRatio = 0.66f,
                stiffness = scaledStiffness(Spring.StiffnessMedium, speedScale)
            )
            // Fallback safe guard isn't needed since enum is exhaustive
        }
    }

    fun applyCoverTransform(
        scope: GraphicsLayerScope,
        style: CoverSwitchStyle,
        signedOffset: Float
    ) {
        val absOffset = signedOffset.absoluteValue.coerceIn(0f, 1.5f)
        val t = (1f - absOffset).coerceIn(0f, 1f)
        when (style) {
            CoverSwitchStyle.CUBIC_GLIDE -> {
                val s = lerp(0.92f, 1f, t)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = lerp(0.58f, 1f, t)
                scope.rotationY = 0f
                scope.translationX = 0f
            }

            CoverSwitchStyle.SPRING_CAROUSEL -> {
                val s = lerp(0.94f, 1f, t)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = lerp(0.72f, 1f, t)
                scope.rotationY = 0f
                scope.translationX = 0f
            }

            CoverSwitchStyle.DEPTH_STACK -> {
                val s = lerp(0.84f, 1f, t)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = lerp(0.32f, 1f, t)
                scope.rotationY = 0f
                scope.translationX = if (signedOffset < 0f) signedOffset * scope.size.width * -0.18f else 0f
            }

            CoverSwitchStyle.COVER_FLOW_3D -> {
                val s = lerp(0.86f, 1f, t)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = lerp(0.50f, 1f, t)
                scope.cameraDistance = 14f * scope.density
                scope.rotationY = (signedOffset * -18f).coerceIn(-22f, 22f)
                scope.translationX = 0f
            }

            CoverSwitchStyle.SCALE_CROSSFADE -> {
                val s = lerp(0.90f, 1f, t)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = t * t
                scope.rotationY = 0f
                // Cancel horizontal page displacement so covers dissolve in-place
                scope.translationX = -signedOffset * scope.size.width
            }

            CoverSwitchStyle.VINYL_SNAP -> {
                val s = lerp(0.96f, 1f, t)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = lerp(0.68f, 1f, t)
                scope.rotationY = 0f
                scope.translationX = 0f
            }

            CoverSwitchStyle.PLAYFUL_BOUNCE -> {
                val s = lerp(0.89f, 1f, t)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = lerp(0.62f, 1f, t)
                scope.rotationZ = (signedOffset * -2.2f).coerceIn(-4f, 4f)
                scope.rotationY = 0f
                scope.translationX = 0f
            }
        }
    }

    fun trackTextTransition(
        style: ControlsAnimStyle,
        direction: Int,
        speedScale: Float
    ): ContentTransform {
        val dir = if (direction >= 0) 1 else -1
        return when (style) {
            ControlsAnimStyle.SLIDE_MORPH -> {
                val inMs = scaledMs(240, speedScale)
                val outMs = scaledMs(160, speedScale)
                (slideInHorizontally(tween(inMs, easing = AppleExpoEasing)) { w -> dir * (w / 4) } +
                    fadeIn(tween(inMs))) togetherWith
                    (slideOutHorizontally(tween(outMs, easing = FastOutSlowInEasing)) { w -> -dir * (w / 5) } +
                        fadeOut(tween(outMs)))
            }

            ControlsAnimStyle.CLEAN_FADE -> {
                val ms = scaledMs(200, speedScale)
                fadeIn(tween(ms, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(scaledMs(140, speedScale)))
            }

            ControlsAnimStyle.BOUNCY_TACTILE -> {
                val ms = scaledMs(260, speedScale)
                (slideInHorizontally(
                    spring(dampingRatio = 0.72f, stiffness = scaledStiffness(Spring.StiffnessMedium, speedScale))
                ) { w -> dir * (w / 3) } + fadeIn(tween(ms))) togetherWith
                    (slideOutHorizontally(tween(scaledMs(140, speedScale))) { w -> -dir * (w / 4) } +
                        fadeOut(tween(scaledMs(130, speedScale))))
            }

            ControlsAnimStyle.CRISP_MINIMAL -> {
                val ms = scaledMs(100, speedScale)
                fadeIn(tween(ms)) togetherWith fadeOut(tween(ms))
            }
        }
    }

    fun playIconSpec(style: ControlsAnimStyle, speedScale: Float): ContentTransform {
        return when (style) {
            ControlsAnimStyle.CRISP_MINIMAL -> {
                val ms = scaledMs(90, speedScale)
                fadeIn(tween(ms)) togetherWith fadeOut(tween(ms))
            }
            ControlsAnimStyle.BOUNCY_TACTILE -> {
                val inMs = scaledMs(170, speedScale)
                val outMs = scaledMs(90, speedScale)
                (fadeIn(tween(inMs)) + scaleIn(spring(dampingRatio = 0.58f, stiffness = scaledStiffness(Spring.StiffnessMedium, speedScale)), 0.65f)) togetherWith
                    (fadeOut(tween(outMs)) + scaleOut(tween(outMs), 0.75f))
            }
            else -> {
                val inMs = scaledMs(140, speedScale)
                val outMs = scaledMs(90, speedScale)
                (fadeIn(tween(inMs)) + scaleIn(tween(inMs), 0.74f)) togetherWith
                    (fadeOut(tween(outMs)) + scaleOut(tween(outMs), 0.74f))
            }
        }
    }

    fun formatSelectedConfig(settings: AppSettings): String {
        val speedStr = String.format(Locale.US, "%.1f", settings.animSpeedScale)
        return buildString {
            appendLine("0xSong Motion Config:")
            appendLine("• Переход в плеер: ${settings.playerOpenStyle.name} (${settings.playerOpenStyle.labelRu})")
            appendLine("• Перелистывание в плеере: ${settings.coverSwitchStyle.name} (${settings.coverSwitchStyle.labelRu})")
            appendLine("• Свайп на главной: ${settings.homeSwipeStyle.name} (${settings.homeSwipeStyle.labelRu})")
            appendLine("• Кнопки и текст: ${settings.controlsAnimStyle.name} (${settings.controlsAnimStyle.labelRu})")
            append("• Скорость анимаций: ${speedStr}x")
        }
    }

    /**
     * Unified 0f..1f AnimationSpec driving the persistent NowPlayingScreen sheet
     * (zero mount/unmount flicker, 1:1 gesture continuity).
     */
    fun playerProgressSpec(
        style: PlayerOpenStyle,
        opening: Boolean,
        speedScale: Float
    ): AnimationSpec<Float> {
        return when (style) {
            PlayerOpenStyle.SHEET_SPRING -> spring(
                dampingRatio = if (opening) 0.90f else 0.96f,
                stiffness = scaledStiffness(if (opening) Spring.StiffnessMediumLow else Spring.StiffnessMedium, speedScale)
            )
            PlayerOpenStyle.SHEET_IOS_EXPO -> tween(
                durationMillis = scaledMs(if (opening) 360 else 280, speedScale),
                easing = AppleExpoEasing
            )
            PlayerOpenStyle.DEPTH_DECK -> tween(
                durationMillis = scaledMs(if (opening) 380 else 290, speedScale),
                easing = AppleExpoEasing
            )
            PlayerOpenStyle.ZOOM_CENTER -> tween(
                durationMillis = scaledMs(if (opening) 280 else 220, speedScale),
                easing = SmoothDecelEasing
            )
            PlayerOpenStyle.SHARED_COVER_FLIGHT -> tween(
                durationMillis = scaledMs(if (opening) 320 else 270, speedScale),
                easing = AppleExpoEasing
            )
            PlayerOpenStyle.MINIMAL_FADE -> tween(
                durationMillis = scaledMs(if (opening) 240 else 190, speedScale),
                easing = FastOutSlowInEasing
            )
            PlayerOpenStyle.INSTANT_SNAP -> snap()
        }
    }

    /**
     * Pure draw-phase GPU transform for the persistent NowPlayingScreen container.
     * Parks completely off-screen when collapsed so underlying tabs receive all touches cleanly.
     */
    fun applyPlayerSheetTransform(
        scope: GraphicsLayerScope,
        style: PlayerOpenStyle,
        progress: Float
    ) {
        val p = progress.coerceIn(0f, 1.05f)
        if (p <= 0.001f) {
            scope.alpha = 0f
            scope.translationY = scope.size.height + 240f
            scope.scaleX = 1f
            scope.scaleY = 1f
            return
        }
        val clamped = p.coerceIn(0f, 1f)
        when (style) {
            PlayerOpenStyle.SHEET_SPRING,
            PlayerOpenStyle.SHEET_IOS_EXPO,
            PlayerOpenStyle.DEPTH_DECK -> {
                scope.alpha = 1f
                scope.scaleX = 1f
                scope.scaleY = 1f
                scope.translationY = (1f - clamped) * scope.size.height
            }
            PlayerOpenStyle.ZOOM_CENTER -> {
                val s = lerp(0.90f, 1f, clamped)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = clamped
                scope.translationY = 0f
            }
            PlayerOpenStyle.SHARED_COVER_FLIGHT,
            PlayerOpenStyle.MINIMAL_FADE -> {
                scope.scaleX = 1f
                scope.scaleY = 1f
                scope.alpha = clamped
                scope.translationY = 0f
            }
            PlayerOpenStyle.INSTANT_SNAP -> {
                scope.scaleX = 1f
                scope.scaleY = 1f
                scope.alpha = if (clamped > 0.5f) 1f else 0f
                scope.translationY = if (clamped > 0.5f) 0f else scope.size.height + 240f
            }
        }
    }

    /**
     * Pure matrix GPU transform for the main scaffold backdrop while NowPlayingScreen slides over it.
     * NEVER sets alpha < 1f so HWUI never allocates a full-screen offscreen RenderTarget!
     * Use [backdropScrimAlpha] on a single drawBehind black quad instead.
     */
    fun applyBackdropTransform(
        scope: GraphicsLayerScope,
        style: PlayerOpenStyle,
        progress: Float
    ) {
        val p = progress.coerceIn(0f, 1f)
        when (style) {
            PlayerOpenStyle.DEPTH_DECK -> {
                val s = lerp(1f, 0.91f, p)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = 1f
            }
            PlayerOpenStyle.SHEET_SPRING -> {
                val s = lerp(1f, 0.955f, p)
                scope.scaleX = s
                scope.scaleY = s
                scope.alpha = 1f
            }
            else -> {
                scope.scaleX = 1f
                scope.scaleY = 1f
                scope.alpha = 1f
            }
        }
    }

    /**
     * Lightweight black scrim alpha drawn as a single GPU quad between backdrop and NowPlayingScreen.
     */
    fun backdropScrimAlpha(
        style: PlayerOpenStyle,
        progress: Float
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        return when (style) {
            PlayerOpenStyle.DEPTH_DECK -> lerp(0f, 0.45f, p)
            PlayerOpenStyle.SHEET_SPRING -> lerp(0f, 0.22f, p)
            else -> 0f
        }
    }

    fun instantSpec(): AnimationSpec<Float> = snap()
}
