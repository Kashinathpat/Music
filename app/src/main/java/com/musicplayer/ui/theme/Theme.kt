package com.musicplayer.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.musicplayer.ThemeMode

val LocalMusicTokens = staticCompositionLocalOf {
    MusicTokens.fromHue(MusicTokens.DEFAULT_HUE, isLight = false)
}

@Composable
fun MusicExpressiveTheme(
    targetHue: Float,
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isLight = when (themeMode) {
        ThemeMode.LIGHT -> true
        ThemeMode.DARK -> false
        ThemeMode.SYSTEM -> !isSystemInDarkTheme()
    }
    val reducedMotion = rememberReducedMotion()
    val hueAnim = remember { Animatable(Oklch.normalizeHue(targetHue)) }

    LaunchedEffect(targetHue, reducedMotion) {
        val current = hueAnim.value
        val normalizedTarget = Oklch.normalizeHue(targetHue)
        val delta = Oklch.shortestHueDelta(current, normalizedTarget)
        if (delta == 0f) return@LaunchedEffect
        if (reducedMotion) {
            hueAnim.snapTo(current + delta)
        } else {
            hueAnim.animateTo(
                targetValue = current + delta,
                animationSpec = tween(durationMillis = 700, easing = AppMotion.EaseEmphasized)
            )
        }
    }

    val tokens = MusicTokens.fromHue(hueAnim.value, isLight = isLight)
    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = tokens.pri,
            onPrimary = tokens.onPri,
            primaryContainer = tokens.sec,
            onPrimaryContainer = tokens.onSec,
            secondary = tokens.sec,
            onSecondary = tokens.onSec,
            tertiary = tokens.ter,
            onTertiary = tokens.onTer,
            background = tokens.surface,
            onBackground = tokens.on,
            surface = tokens.surface,
            onSurface = tokens.on,
            surfaceVariant = tokens.c1,
            onSurfaceVariant = tokens.on2
        )
    } else {
        darkColorScheme(
            primary = tokens.pri,
            onPrimary = tokens.onPri,
            primaryContainer = tokens.sec,
            onPrimaryContainer = tokens.onSec,
            secondary = tokens.sec,
            onSecondary = tokens.onSec,
            tertiary = tokens.ter,
            onTertiary = tokens.onTer,
            background = tokens.surface,
            onBackground = tokens.on,
            surface = tokens.surface,
            onSurface = tokens.on,
            surfaceVariant = tokens.c1,
            onSurfaceVariant = tokens.on2
        )
    }

    CompositionLocalProvider(LocalMusicTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
