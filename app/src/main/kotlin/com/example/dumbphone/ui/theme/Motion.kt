package com.example.dumbphone.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Crisp, calm monochrome motion tokens shared across onboarding, home, lock, and settings.
 */
object MonoMotion {
    const val DurationQuick = 160
    const val DurationStandard = 260
    const val DurationCalm = 340

    val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseInOut = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    fun onboardingStepTransition(forward: Boolean): ContentTransform {
        val enterOffset: (Int) -> Int = { width -> if (forward) (width * 0.14f).toInt() else -(width * 0.14f).toInt() }
        val exitOffset: (Int) -> Int = { width -> if (forward) -(width * 0.08f).toInt() else (width * 0.08f).toInt() }
        return (
            slideInHorizontally(
                animationSpec = tween(DurationCalm, easing = EaseOut),
                initialOffsetX = enterOffset,
            ) + fadeIn(tween(DurationCalm, easing = EaseOut))
            ).togetherWith(
            slideOutHorizontally(
                animationSpec = tween(DurationQuick, easing = EaseOut),
                targetOffsetX = exitOffset,
            ) + fadeOut(tween(DurationQuick, easing = EaseOut)),
        )
    }

    fun calmExpandVertically(): EnterTransition =
        expandVertically(tween(DurationStandard, easing = EaseOut)) +
            fadeIn(tween(DurationStandard, easing = EaseOut))

    fun calmShrinkVertically(): ExitTransition =
        shrinkVertically(tween(DurationQuick, easing = EaseOut)) +
            fadeOut(tween(DurationQuick, easing = EaseOut))

    fun modalSlideUpEnter(): EnterTransition =
        slideInVertically(
            animationSpec = tween(DurationStandard, easing = EaseOut),
            initialOffsetY = { (it * 0.06f).toInt() },
        ) + fadeIn(tween(DurationStandard, easing = EaseOut))

    fun modalSlideDownExit(): ExitTransition =
        slideOutVertically(
            animationSpec = tween(DurationQuick, easing = EaseOut),
            targetOffsetY = { (it * 0.06f).toInt() },
        ) + fadeOut(tween(DurationQuick, easing = EaseOut))

    fun lateralSlideInEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(DurationStandard, easing = EaseOut),
            initialOffsetX = { (it * 0.06f).toInt() },
        ) + fadeIn(tween(DurationStandard, easing = EaseOut))

    fun lateralSlideOutExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(DurationQuick, easing = EaseOut),
            targetOffsetX = { (it * 0.06f).toInt() },
        ) + fadeOut(tween(DurationQuick, easing = EaseOut))

    fun calmCrossfade(): ContentTransform =
        (
            fadeIn(tween(DurationCalm, easing = EaseOut)) +
                scaleIn(
                    initialScale = 0.985f,
                    animationSpec = tween(DurationCalm, easing = EaseOut),
                )
            ).togetherWith(fadeOut(tween(DurationQuick, easing = EaseOut)))
}

fun Modifier.pressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
