package com.example.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

object IosMotion {
    /**
     * Smooth Apple-like cubic-bezier deceleration curve used across iOS navigation & sheet motion.
     */
    val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    const val NAV_DURATION_MS = 340
    const val TAB_DURATION_MS = 220
    const val SHEET_DURATION_MS = 360

    fun pushEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(durationMillis = NAV_DURATION_MS, easing = EaseOut),
            initialOffsetX = { fullWidth -> fullWidth }
        ) + fadeIn(animationSpec = tween(durationMillis = 180, easing = EaseOut))

    fun pushExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = NAV_DURATION_MS, easing = EaseOut),
            targetOffsetX = { fullWidth -> -(fullWidth / 4) }
        ) + fadeOut(animationSpec = tween(durationMillis = NAV_DURATION_MS, easing = EaseOut), targetAlpha = 0.82f)

    fun popEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(durationMillis = NAV_DURATION_MS, easing = EaseOut),
            initialOffsetX = { fullWidth -> -(fullWidth / 4) }
        ) + fadeIn(animationSpec = tween(durationMillis = NAV_DURATION_MS, easing = EaseOut), initialAlpha = 0.82f)

    fun popExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = NAV_DURATION_MS, easing = EaseOut),
            targetOffsetX = { fullWidth -> fullWidth }
        ) + fadeOut(animationSpec = tween(durationMillis = 220, delayMillis = 60, easing = EaseOut))

    fun sheetEnter(): EnterTransition =
        slideInVertically(
            animationSpec = tween(durationMillis = SHEET_DURATION_MS, easing = EaseOut),
            initialOffsetY = { fullHeight -> fullHeight }
        ) + fadeIn(animationSpec = tween(durationMillis = 220, easing = EaseOut))

    fun sheetExit(): ExitTransition =
        slideOutVertically(
            animationSpec = tween(durationMillis = SHEET_DURATION_MS, easing = EaseOut),
            targetOffsetY = { fullHeight -> fullHeight }
        ) + fadeOut(animationSpec = tween(durationMillis = 240, easing = EaseOut))

    fun tabEnter(): EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = EaseOut)) +
            scaleIn(
                initialScale = 0.985f,
                animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = EaseOut)
            )

    fun tabExit(): ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = 180, easing = EaseOut)) +
            scaleOut(
                targetScale = 0.99f,
                animationSpec = tween(durationMillis = 180, easing = EaseOut)
            )
}

fun Modifier.iosBounceClick(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ios_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun Modifier.iosSpringClickable(
    pressedScale: Float = 0.965f,
    enableHaptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val currentOnClick by androidx.compose.runtime.rememberUpdatedState(onClick)
    this
        .iosBounceClick(
            interactionSource = interactionSource,
            pressedScale = pressedScale
        )
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current
        ) {
            if (enableHaptic) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            currentOnClick()
        }
}
