package com.musicplayer

import androidx.compose.ui.graphics.Color

data class MusicPalette(
    val base: String,
    val accent: String,
    val onAccent: String,
    val accentSoft: String,
    val bg0: String,
    val bg1: String,
    val surface: String,
    val text: String,
    val sub: String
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

data class Spot(
    val x: Float,
    val y: Float,
    val r: Float,
    val color: String // Hex or rgba
)

enum class MotifType {
    NONE,
    ARC_S1, // arc(0.32, 0.34, 0.30, 0.006, 'rgba(154,243,224,0.5)')
    ARC_S3  // arc(0.5, 0.2, 0.26, 0.005, 'rgba(255,214,160,0.45)')
}

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val dur: Int, // duration in seconds
    var palette: MusicPalette,
    val spots: List<Spot>,
    val motif: MotifType = MotifType.NONE
)

data class LyricLine(
    val t: Float, // time in seconds
    val line: String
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

data class MusicTemplate(
    val palette: MusicPalette,
    val spots: List<Spot>,
    val motif: MotifType = MotifType.NONE
)

object MusicDatabase {
    val TEMPLATES = listOf(
        MusicTemplate(
            palette = MusicPalette(
                base = "#06100e", accent = "#34e3c4", onAccent = "#04231d", accentSoft = "#9af3e0",
                bg0 = "#081512", bg1 = "#040a09", surface = "#0f1f1c", text = "#eafaf5", sub = "#7f9d97"
            ),
            spots = listOf(
                Spot(0.26f, 0.30f, 0.58f, "#34e3c4"),
                Spot(0.82f, 0.20f, 0.46f, "#0e7490"),
                Spot(0.70f, 0.86f, 0.62f, "#0d9488"),
                Spot(0.12f, 0.84f, 0.40f, "#22a0b4")
            ),
            motif = MotifType.ARC_S1
        ),
        MusicTemplate(
            palette = MusicPalette(
                base = "#120710", accent = "#f0529c", onAccent = "#2c0717", accentSoft = "#ffb3d6",
                bg0 = "#160810", bg1 = "#0a040a", surface = "#211220", text = "#fce9f3", sub = "#a4849a"
            ),
            spots = listOf(
                Spot(0.30f, 0.26f, 0.52f, "#f0529c"),
                Spot(0.86f, 0.40f, 0.50f, "#7c3aed"),
                Spot(0.50f, 0.90f, 0.62f, "#c026d3"),
                Spot(0.10f, 0.62f, 0.34f, "#ff4d9d")
            ),
            motif = MotifType.NONE
        ),
        MusicTemplate(
            palette = MusicPalette(
                base = "#120c05", accent = "#ff9d3c", onAccent = "#2c1402", accentSoft = "#ffd6a0",
                bg0 = "#140d06", bg1 = "#0a0603", surface = "#211808", text = "#fbeede", sub = "#a8927a"
            ),
            spots = listOf(
                Spot(0.50f, 0.16f, 0.50f, "#ffb24d"),
                Spot(0.20f, 0.60f, 0.52f, "#f97316"),
                Spot(0.86f, 0.82f, 0.56f, "#e2484d"),
                Spot(0.82f, 0.24f, 0.30f, "#ffd28c")
            ),
            motif = MotifType.ARC_S3
        ),
        MusicTemplate(
            palette = MusicPalette(
                base = "#070b16", accent = "#5b8cff", onAccent = "#04102e", accentSoft = "#b9cdff",
                bg0 = "#080c18", bg1 = "#04060f", surface = "#101729", text = "#e6ecfb", sub = "#8593b8"
            ),
            spots = listOf(
                Spot(0.25f, 0.30f, 0.52f, "#5b8cff"),
                Spot(0.82f, 0.24f, 0.46f, "#4cc9f0"),
                Spot(0.60f, 0.86f, 0.62f, "#3b59db"),
                Spot(0.14f, 0.80f, 0.34f, "#7896ff")
            ),
            motif = MotifType.NONE
        )
    )
}
