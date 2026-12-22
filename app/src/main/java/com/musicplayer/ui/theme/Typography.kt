package com.musicplayer.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Typography tokens using Android's default system font ([FontFamily.Default])
 * matched to the redesign's scale, weights, line heights, and tabular digits.
 */
object AppType {
    private val base = FontFamily.Default

    val screenTitle = TextStyle(
        fontFamily = base,
        fontSize = 52.sp,
        lineHeight = 52.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.02).em
    )

    val emptyTitle = TextStyle(
        fontFamily = base,
        fontSize = 28.sp,
        lineHeight = 32.2.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.015).em
    )

    val emptyBody = TextStyle(
        fontFamily = base,
        fontSize = 15.sp,
        lineHeight = 21.75.sp,
        fontWeight = FontWeight.Normal
    )

    val rowTitle = TextStyle(
        fontFamily = base,
        fontSize = 17.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold
    )

    val rowArtist = TextStyle(
        fontFamily = base,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    )

    val rowDuration = TextStyle(
        fontFamily = base,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    )

    val miniTitle = TextStyle(
        fontFamily = base,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold
    )

    val miniArtist = TextStyle(
        fontFamily = base,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    )

    val playerFrom = TextStyle(
        fontFamily = base,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    )

    val playerAlbum = TextStyle(
        fontFamily = base,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold
    )

    val playerTitle = TextStyle(
        fontFamily = base,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.01).em
    )

    val playerArtist = TextStyle(
        fontFamily = base,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    )

    val playerLyricPreview = TextStyle(
        fontFamily = base,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    )

    val timeLabel = TextStyle(
        fontFamily = base,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    )

    val lyricsHeaderTitle = TextStyle(
        fontFamily = base,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold
    )

    val lyricsHeaderArtist = TextStyle(
        fontFamily = base,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    )

    val lyricLine = TextStyle(
        fontFamily = base,
        fontSize = 30.sp,
        lineHeight = 35.4.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.01).em
    )

    val sectionLabel = TextStyle(
        fontFamily = base,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold
    )

    val cardTitle = TextStyle(
        fontFamily = base,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold
    )

    val cardSub = TextStyle(
        fontFamily = base,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal
    )

    val pillButton = TextStyle(
        fontFamily = base,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold
    )

    val ctaLabel = TextStyle(
        fontFamily = base,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold
    )
}
