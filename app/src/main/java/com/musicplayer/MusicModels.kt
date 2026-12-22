package com.musicplayer

import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class MusicPalette(
    val base: String,
    val accent: String,
    val onAccent: String,
    val accentSoft: String,
    val bg0: String,
    val bg1: String,
    val surface: String,
    val text: String,
    val sub: String,
    val hue: Float = 295f
) {
    fun getBaseColor() = parseColor(base)
    fun getAccentColor() = parseColor(accent)
    fun getOnAccentColor() = parseColor(onAccent)
    fun getAccentSoftColor() = parseColor(accentSoft)
    fun getBg0Color() = parseColor(bg0)
    fun getBg1Color() = parseColor(bg1)
    fun getSurfaceColor() = parseColor(surface)
    fun getTextColor() = parseColor(text)
    fun getSubColor() = parseColor(sub)
}

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val dur: Int, // duration in seconds
    var palette: MusicPalette,
    val albumId: Long = -1L,
    val folder: String = ""
)

data class LyricLine(
    val t: Float, // time in seconds
    val line: String
)

data class LyricsData(
    val lines: List<LyricLine> = emptyList(),
    val synced: Boolean = false
)

// Helper to parse hex strings like "#081512" or colors with alpha into Compose Color
fun parseColor(hex: String): Color {
    val clean = hex.removePrefix("#")
    return try {
        if (clean.length == 8) {
            Color(clean.toLong(16))
        } else if (clean.length == 6) {
            Color((0xFF000000 or clean.toLong(16)).toInt())
        } else {
            Color.White
        }
    } catch (e: Exception) {
        Color.White
    }
}

object MusicDatabase {
    val DEFAULT_PALETTE = MusicPalette(
        base = "#06100e", accent = "#34e3c4", onAccent = "#04231d", accentSoft = "#9af3e0",
        bg0 = "#081512", bg1 = "#040a09", surface = "#0f1f1c", text = "#eafaf5", sub = "#7f9d97",
        hue = 295f
    )
}
