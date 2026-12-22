package com.musicplayer.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Spring and easing curves converted from the HTML prototype's normalized
 * damped oscillators (SPRING: z=0.6, w=13; SOFT: z=0.8, w=11) using
 * stiffness = (w / durationSec)^2.
 */
object AppMotion {
    val EaseEmphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EaseExit = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

    fun <T> springSnap(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.6f, stiffness = 1380f, visibilityThreshold = visibilityThreshold)

    fun <T> springSwitch(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.6f, stiffness = 1056f, visibilityThreshold = visibilityThreshold)

    fun <T> springControls(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.6f, stiffness = 835f, visibilityThreshold = visibilityThreshold)

    fun <T> springRow(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.6f, stiffness = 676f, visibilityThreshold = visibilityThreshold)

    fun <T> springSlow(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.6f, stiffness = 470f, visibilityThreshold = visibilityThreshold)

    fun <T> springBadge(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.6f, stiffness = 345f, visibilityThreshold = visibilityThreshold)

    fun <T> softEnter(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.8f, stiffness = 598f, visibilityThreshold = visibilityThreshold)

    fun <T> softTransition(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.8f, stiffness = 525f, visibilityThreshold = visibilityThreshold)

    fun <T> softArtScale(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.8f, stiffness = 336f, visibilityThreshold = visibilityThreshold)

    fun <T> softArtSlide(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.8f, stiffness = 286f, visibilityThreshold = visibilityThreshold)

    fun <T> softSpin(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = 0.8f, stiffness = 149f, visibilityThreshold = visibilityThreshold)
}

@Composable
fun rememberReducedMotion(): Boolean = remember {
    try {
        !ValueAnimator.areAnimatorsEnabled()
    } catch (_: Throwable) {
        false
    }
}
