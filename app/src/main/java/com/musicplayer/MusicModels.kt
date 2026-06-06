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
    val palette: MusicPalette,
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

object MusicDatabase {
    val SONGS = listOf(
        Song(
            id = "s1",
            title = "Slow Dissolve",
            artist = "Nala Reverie",
            album = "Tidewater",
            dur = 218,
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
        Song(
            id = "s2",
            title = "Velour",
            artist = "Marisol Vane",
            album = "After Hours Club",
            dur = 247,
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
        Song(
            id = "s3",
            title = "Amber Static",
            artist = "Coast & Ember",
            album = "Goldlight",
            dur = 199,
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
        Song(
            id = "s4",
            title = "Cobalt Hour",
            artist = "Ilya Frost",
            album = "Northern Wire",
            dur = 263,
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

    val LYRICS = mapOf(
        "s1" to listOf(
            LyricLine(0f, "[intro]"),
            LyricLine(14f, "Low tide pulling at the seams"),
            LyricLine(22f, "of everything I used to be"),
            LyricLine(31f, "You hum a note I half-remember"),
            LyricLine(40f, "and the whole room turns to water"),
            LyricLine(52f, "Slow dissolve, slow dissolve"),
            LyricLine(61f, "watch the hard edges go soft"),
            LyricLine(73f, "Hold me while the color runs"),
            LyricLine(82f, "till there is nothing left to lose"),
            LyricLine(95f, "Slow dissolve, slow dissolve")
        ),
        "s2" to listOf(
            LyricLine(0f, "[intro]"),
            LyricLine(12f, "Velvet light on the back wall"),
            LyricLine(21f, "a glass of something amber"),
            LyricLine(30f, "You move like the bass line"),
            LyricLine(39f, "slow and a little dangerous"),
            LyricLine(51f, "After hours, we are weightless"),
            LyricLine(60f, "spinning in the afterglow"),
            LyricLine(72f, "Tell me that the night is endless"),
            LyricLine(81f, "tell me we don't have to go")
        ),
        "s3" to listOf(
            LyricLine(0f, "[intro]"),
            LyricLine(10f, "Static on the radio dial"),
            LyricLine(19f, "gold dust on the dashboard"),
            LyricLine(28f, "We drove until the morning"),
            LyricLine(37f, "burned the whole sky open"),
            LyricLine(49f, "Amber static, amber static"),
            LyricLine(58f, "humming through the quiet"),
            LyricLine(70f, "Every mile a little lighter"),
            LyricLine(79f, "every mile a little free")
        ),
        "s4" to listOf(
            LyricLine(0f, "[intro]"),
            LyricLine(13f, "Cobalt hour, the city exhales"),
            LyricLine(22f, "neon bleeding in the rain"),
            LyricLine(31f, "You are a signal in the static"),
            LyricLine(40f, "a warm light down the wire"),
            LyricLine(52f, "Hold the line, hold the line"),
            LyricLine(61f, "I can hear you in the noise"),
            LyricLine(73f, "Cobalt hour, do not fade yet"),
            LyricLine(82f, "stay until the morning comes")
        )
    )
}
