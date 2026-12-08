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
