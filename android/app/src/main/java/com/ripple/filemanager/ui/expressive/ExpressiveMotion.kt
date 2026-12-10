package com.ripple.filemanager.ui.expressive

import android.animation.ValueAnimator
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.random.Random

/**
 * Global in-app toggle controlling playful Expressive animations.
 */
val LocalAnimationsEnabled = compositionLocalOf { true }

enum class AmbientMotionStyle {
    CIRCLE_SPIN,
    SQUARE_BOUNCE,
    GENTLE_WIGGLE,
    PULSE_BREATHE,
    FLOAT_BOB,
    TWINKLE_POP
}

object AmbientMotionSession {
    val sessionSeed: Int = Random.nextInt(100_000)

    fun pickStyle(
        seedKey: String,
        pool: List<AmbientMotionStyle> = AmbientMotionStyle.entries
    ): AmbientMotionStyle {
        val raw = (seedKey.hashCode() xor (sessionSeed * 31))
        val idx = abs(raw) % pool.size
        return pool[idx]
    }
}

/**
 * Centralized motion tokens and helpers for the Expressive design system.
 *
 * PRINCIPLES:
 * - One motion vocabulary reused app-wide:
 *   - [SpringSpec]: for anything that settles into place (sheets, FAB rotation, selection checks, pill/tab switches, item layout).
 *   - [FastTween], [FadeTween]: for elements that appear or disappear (toasts, scrims, content crossfades).
 * - Full reduce-motion support: checks system animation scales and provides instant / simplified fallbacks.
 */
object ExpressiveMotion {

    /**
     * Spatial springs (Material 3 Expressive): allow controlled bounce for movement, bounds, and shape morphs.
     */
    val SpatialFast: SpringSpec<Float> = spring(
        dampingRatio = 0.65f,
        stiffness = 1400f
    )

    val SpatialDefault: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    val SpatialSlow: SpringSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 300f
    )

    /**
     * Effects springs (Material 3 Expressive): critically damped (zero overshoot) for color, alpha, and elevation.
     */
    val EffectsFast: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 3800f
    )

    val EffectsDefault: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1600f
    )

    val EffectsColorSpec: SpringSpec<Color> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1600f
    )

    /**
     * Shared spring spec for anything that settles into place.
     * Medium bouncy damping with medium stiffness provides a lively yet purposeful tactile feel.
     */
    val SpringSpec: SpringSpec<Float> = SpatialDefault

    val DpSpringSpec: SpringSpec<Dp> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    val DpSpatialSpec: SpringSpec<Dp> = DpSpringSpec

    val IntOffsetSpringSpec: SpringSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    val IntSizeSpringSpec: SpringSpec<IntSize> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    /**
     * Fast tween for appearance transitions (200ms).
     */
    val FastTween: TweenSpec<Float> = tween(
        durationMillis = 200,
        easing = FastOutSlowInEasing
    )

    val FastDpTween: TweenSpec<Dp> = tween(
        durationMillis = 200,
        easing = FastOutSlowInEasing
    )

    val IntOffsetFastTween: TweenSpec<IntOffset> = tween(
        durationMillis = 200,
        easing = FastOutSlowInEasing
    )

    val IntOffsetExitTween: TweenSpec<IntOffset> = tween(
        durationMillis = 180,
        easing = FastOutSlowInEasing
    )

    val IntSizeFastTween: TweenSpec<IntSize> = tween(
        durationMillis = 200,
        easing = FastOutSlowInEasing
    )

    val IntSizeExitTween: TweenSpec<IntSize> = tween(
        durationMillis = 180,
        easing = FastOutSlowInEasing
    )

    /**
     * Standard fade tween for disappearing elements and scrims (180ms).
     */
    val FadeTween: TweenSpec<Float> = tween(
        durationMillis = 180,
        easing = LinearEasing
    )

    /**
     * Exit tween for collapsing items (180ms).
     */
    val ExitTween: TweenSpec<Float> = tween(
        durationMillis = 180,
        easing = FastOutSlowInEasing
    )

    /**
     * Color transition tween (200ms).
     */
    val ColorTween: TweenSpec<Color> = tween(
        durationMillis = 200,
        easing = FastOutSlowInEasing
    )

    /**
     * Material 3 Emphasized easing curve for smooth screen/sheet slides.
     */
    val EmphasizedEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun expandFadeEnter(reduced: Boolean): EnterTransition = if (reduced) {
        fadeIn(snap())
    } else {
        expandVertically(animationSpec = IntSizeSpringSpec) + fadeIn(animationSpec = FastTween)
    }

    fun shrinkFadeExit(reduced: Boolean): ExitTransition = if (reduced) {
        fadeOut(snap())
    } else {
        shrinkVertically(animationSpec = IntSizeExitTween) + fadeOut(animationSpec = FadeTween)
    }

    fun popEnter(reduced: Boolean): EnterTransition = if (reduced) {
        fadeIn(snap())
    } else {
        scaleIn(initialScale = 0.86f, animationSpec = SpatialFast) + fadeIn(animationSpec = FastTween)
    }

    fun popExit(reduced: Boolean): ExitTransition = if (reduced) {
        fadeOut(snap())
    } else {
        scaleOut(targetScale = 0.86f, animationSpec = EffectsFast) + fadeOut(animationSpec = FadeTween)
    }

    fun slideUpEnter(reduced: Boolean): EnterTransition = if (reduced) {
        fadeIn(snap())
    } else {
        slideInVertically(initialOffsetY = { it }, animationSpec = IntOffsetSpringSpec) +
            fadeIn(animationSpec = FastTween)
    }

    fun slideDownExit(reduced: Boolean): ExitTransition = if (reduced) {
        fadeOut(snap())
    } else {
        slideOutVertically(targetOffsetY = { it }, animationSpec = IntOffsetExitTween) +
            fadeOut(animationSpec = FadeTween)
    }

    /**
     * Returns true if animations should be disabled or simplified due to:
     * - Compose preview mode (LocalInspectionMode)
     * - System reduce-motion / animator duration scale == 0
     * - System transition animation scale == 0
     */
    @Composable
    fun isReducedMotion(): Boolean {
        if (LocalInspectionMode.current) return true
        if (!LocalAnimationsEnabled.current) return true
        val context = LocalContext.current
        return remember(context) {
            try {
                val resolver = context.contentResolver
                val transitionScale = Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
                val animatorScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
                val valueAnimatorScale = ValueAnimator.getDurationScale()
                transitionScale == 0f || animatorScale == 0f || valueAnimatorScale == 0f
            } catch (e: Exception) {
                ValueAnimator.getDurationScale() == 0f
            }
        }
    }
}

/**
 * Reusable press-scale modifier for tappable elements (cookie buttons, chips, cards, rows).
 * Scales down to [pressedScale] (default 96%) on touch down, springs back on touch release.
 * Respects system reduce-motion settings.
 */
fun Modifier.pressScale(
    pressedScale: Float = 0.96f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val reduced = ExpressiveMotion.isReducedMotion()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduced) pressedScale else 1f,
        animationSpec = if (reduced) snap() else ExpressiveMotion.SpringSpec,
        label = "press_scale"
    )

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Material 3 Expressive press modifier that springs both scale and corner radius
 * from [restingRadius] to [pressedRadius] for tactile interactive morphing.
 */
fun Modifier.expressivePressMorph(
    restingRadius: Dp,
    pressedRadius: Dp = (restingRadius * 0.55f),
    pressedScale: Float = 0.96f,
    interactionSource: MutableInteractionSource
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reduced = ExpressiveMotion.isReducedMotion()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduced) pressedScale else 1f,
        animationSpec = if (reduced) snap() else ExpressiveMotion.SpatialFast,
        label = "expressive_press_scale"
    )
    val radius by animateDpAsState(
        targetValue = if (isPressed && !reduced) pressedRadius else restingRadius,
        animationSpec = if (reduced) snap() else DpSpringSpec,
        label = "expressive_press_radius"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(RoundedCornerShape(radius))
}

private val DpSpringSpec: SpringSpec<Dp> = ExpressiveMotion.DpSpringSpec

/**
 * Smooth continuous spin modifier ideal for circular/cookie badges & geometric shapes.
 */
fun Modifier.ambientSpin(
    durationMillis: Int = 9000,
    reverse: Boolean = false
): Modifier = composed {
    if (ExpressiveMotion.isReducedMotion()) return@composed this
    val transition = rememberInfiniteTransition(label = "ambient_spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reverse) -360f else 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_angle"
    )
    this.graphicsLayer { rotationZ = angle }
}

/**
 * Applies a randomized (or explicit) lively Expressive micro-animation to chrome icons,
 * search bar icons, trash icon, category icons, and onboarding shapes when animations are enabled.
 */
fun Modifier.expressiveIconMotion(
    seedKey: String,
    forcedStyle: AmbientMotionStyle? = null,
    pool: List<AmbientMotionStyle> = AmbientMotionStyle.entries
): Modifier = composed {
    if (ExpressiveMotion.isReducedMotion()) return@composed this

    val style = remember(seedKey, forcedStyle) {
        forcedStyle ?: AmbientMotionSession.pickStyle(seedKey, pool)
    }
    val phaseDelayMs = remember(seedKey) { (abs(seedKey.hashCode()) % 7) * 180 }
    val transition = rememberInfiniteTransition(label = "icon_motion_$seedKey")

    when (style) {
        AmbientMotionStyle.CIRCLE_SPIN -> {
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 3800
                        0f at (1400 + phaseDelayMs.coerceAtMost(600)) using FastOutSlowInEasing
                        360f at (2700 + phaseDelayMs.coerceAtMost(600))
                        360f at 3800
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "icon_spin"
            )
            this.graphicsLayer { rotationZ = angle }
        }

        AmbientMotionStyle.SQUARE_BOUNCE -> {
            val hop by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2800
                        0f at 900 using FastOutSlowInEasing
                        -4.5f at 1200 using FastOutSlowInEasing
                        1.0f at 1420 using FastOutSlowInEasing
                        -2.0f at 1620 using FastOutSlowInEasing
                        0f at 1850
                        0f at 2800
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "square_hop"
            )
            val squash by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2800
                        1f at 860
                        1.08f at 1200
                        0.92f at 1420
                        1f at 1750
                        1f at 2800
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "square_squash"
            )
            this.graphicsLayer {
                translationY = hop * density
                scaleY = squash
                scaleX = 2f - squash
            }
        }

        AmbientMotionStyle.GENTLE_WIGGLE -> {
            val tilt by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 3200
                        0f at 1000 using FastOutSlowInEasing
                        -12f at 1160 using FastOutSlowInEasing
                        12f at 1320 using FastOutSlowInEasing
                        -7f at 1480 using FastOutSlowInEasing
                        5f at 1620 using FastOutSlowInEasing
                        0f at 1780
                        0f at 3200
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "icon_wiggle"
            )
            this.graphicsLayer { rotationZ = tilt }
        }

        AmbientMotionStyle.PULSE_BREATHE -> {
            val pulse by transition.animateFloat(
                initialValue = 0.94f,
                targetValue = 1.09f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2100 + (phaseDelayMs / 2), easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "icon_pulse"
            )
            this.graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            }
        }

        AmbientMotionStyle.FLOAT_BOB -> {
            val bob by transition.animateFloat(
                initialValue = -3f,
                targetValue = 3f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2000 + (phaseDelayMs / 2), easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "icon_bob"
            )
            this.graphicsLayer { translationY = bob * density }
        }

        AmbientMotionStyle.TWINKLE_POP -> {
            val pop by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2600
                        1f at 700 using FastOutSlowInEasing
                        1.18f at 980 using FastOutSlowInEasing
                        0.94f at 1200 using FastOutSlowInEasing
                        1.04f at 1400 using FastOutSlowInEasing
                        1f at 1600
                        1f at 2600
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "twinkle_scale"
            )
            val rot by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2600
                        0f at 700
                        15f at 980
                        -8f at 1250
                        0f at 1550
                        0f at 2600
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "twinkle_rot"
            )
            this.graphicsLayer {
                scaleX = pop
                scaleY = pop
                rotationZ = rot
            }
        }
    }
}

/**
 * Adds a gentle Expressive entrance + subtle randomized ambient float/scale on screen & section titles.
 */
fun Modifier.expressiveTitleMotion(seedKey: String): Modifier = composed {
    if (ExpressiveMotion.isReducedMotion()) return@composed this

    val style = remember(seedKey) {
        AmbientMotionSession.pickStyle(
            seedKey,
            listOf(
                AmbientMotionStyle.FLOAT_BOB,
                AmbientMotionStyle.PULSE_BREATHE,
                AmbientMotionStyle.GENTLE_WIGGLE
            )
        )
    }
    val enterScale = remember(seedKey) { Animatable(0.94f) }
    val enterOffset = remember(seedKey) { Animatable(6f) }
    LaunchedEffect(seedKey) {
        enterScale.animateTo(1f, ExpressiveMotion.SpatialDefault)
    }
    LaunchedEffect(seedKey) {
        enterOffset.animateTo(0f, ExpressiveMotion.SpatialDefault)
    }

    val transition = rememberInfiniteTransition(label = "title_motion_$seedKey")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "title_wave"
    )

    this.graphicsLayer {
        val ambientScale = when (style) {
            AmbientMotionStyle.PULSE_BREATHE -> 1f + (wave - 0.5f) * 0.03f
            else -> 1f
        }
        val ambientY = when (style) {
            AmbientMotionStyle.FLOAT_BOB -> (wave - 0.5f) * 2.5f * density
            else -> 0f
        }
        val ambientRot = when (style) {
            AmbientMotionStyle.GENTLE_WIGGLE -> (wave - 0.5f) * 0.8f
            else -> 0f
        }
        scaleX = enterScale.value * ambientScale
        scaleY = enterScale.value * ambientScale
        translationY = (enterOffset.value * density) + ambientY
        rotationZ = ambientRot
    }
}
