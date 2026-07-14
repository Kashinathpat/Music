package com.musicplayer

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalMusicPalette = staticCompositionLocalOf<MusicPalette> {
    MusicDatabase.TEMPLATES[0].palette
}

@Composable
fun MusicTheme(
    palette: MusicPalette,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = palette.getAccentColor(),
        onPrimary = palette.getOnAccentColor(),
        primaryContainer = palette.getSurfaceColor(),
        onPrimaryContainer = palette.getTextColor(),
        secondary = palette.getAccentSoftColor(),
        onSecondary = palette.getOnAccentColor(),
        background = palette.getBg1Color(),
        onBackground = palette.getTextColor(),
        surface = palette.getSurfaceColor(),
        onSurface = palette.getTextColor(),
        surfaceVariant = palette.getSurfaceColor(),
        onSurfaceVariant = palette.getSubColor()
    )

    CompositionLocalProvider(LocalMusicPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
