package com.musicplayer.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

object Oklch {
    /**
     * Converts CSS Color 4 OKLCH (L in 0..1, C >= 0, H in degrees) to sRGB Compose [Color],
     * fitting out-of-gamut colors by binary-searching chroma while preserving lightness and hue.
     */
    fun toColor(l: Float, c: Float, hDeg: Float, alpha: Float = 1f): Color {
        val hRad = Math.toRadians(normalizeHue(hDeg).toDouble())
        val cosH = cos(hRad)
        val sinH = sin(hRad)
        val ld = l.toDouble().coerceIn(0.0, 1.0)
        val cd = c.toDouble().coerceAtLeast(0.0)

        var r: Double
        var g: Double
        var b: Double
        val direct = oklabToLinearSrgb(ld, cd * cosH, cd * sinH)
        if (inGamut(direct[0], direct[1], direct[2])) {
            r = direct[0]
            g = direct[1]
            b = direct[2]
        } else {
            var lo = 0.0
            var hi = cd
            var best = oklabToLinearSrgb(ld, 0.0, 0.0)
            repeat(12) {
                val mid = (lo + hi) * 0.5
                val probe = oklabToLinearSrgb(ld, mid * cosH, mid * sinH)
                if (inGamut(probe[0], probe[1], probe[2])) {
                    best = probe
                    lo = mid
                } else {
                    hi = mid
                }
            }
            r = best[0]
            g = best[1]
            b = best[2]
        }

        return Color(
            red = linearToSrgb(r).toFloat().coerceIn(0f, 1f),
            green = linearToSrgb(g).toFloat().coerceIn(0f, 1f),
            blue = linearToSrgb(b).toFloat().coerceIn(0f, 1f),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    /** Extracts approximate OKLCH hue in [0, 360) from an sRGB ARGB color. */
    fun hueOf(argb: Int): Float {
        val r = srgbToLinear(((argb shr 16) and 0xFF) / 255.0)
        val g = srgbToLinear(((argb shr 8) and 0xFF) / 255.0)
        val b = srgbToLinear((argb and 0xFF) / 255.0)

        val l = (0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b).cbrt()
        val m = (0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b).cbrt()
        val s = (0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b).cbrt()

        val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val bb = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        val deg = Math.toDegrees(kotlin.math.atan2(bb, a)).toFloat()
        return normalizeHue(deg)
    }

    fun normalizeHue(h: Float): Float {
        val mod = h % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    /** Signed shortest angular delta in [-180, 180]. */
    fun shortestHueDelta(fromDeg: Float, toDeg: Float): Float {
        val diff = (toDeg - fromDeg + 540f) % 360f
        val wrapped = if (diff < 0f) diff + 360f else diff
        return wrapped - 180f
    }

    private fun Double.cbrt(): Double = kotlin.math.cbrt(this)

    private fun inGamut(r: Double, g: Double, b: Double): Boolean =
        r in 0.0..1.0 && g in 0.0..1.0 && b in 0.0..1.0

    private fun oklabToLinearSrgb(l: Double, a: Double, b: Double): DoubleArray {
        val l_ = l + 0.3963377774 * a + 0.2158037573 * b
        val m_ = l - 0.1055613458 * a - 0.0638541728 * b
        val s_ = l - 0.0894841775 * a - 1.2914855480 * b

        val l3 = l_ * l_ * l_
        val m3 = m_ * m_ * m_
        val s3 = s_ * s_ * s_

        return doubleArrayOf(
            4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3,
            -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3,
            -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3
        )
    }

    private fun linearToSrgb(x: Double): Double {
        val c = x.coerceIn(0.0, 1.0)
        return if (c <= 0.0031308) {
            12.92 * c
        } else {
            1.055 * c.pow(1.0 / 2.4) - 0.055
        }
    }

    private fun srgbToLinear(x: Double): Double =
        if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
}

@Immutable
data class MusicTokens(
    val hue: Float,
    val isLight: Boolean,
    val surface: Color,
    val c1: Color,
    val c2: Color,
    val on: Color,
    val on2: Color,
    val pri: Color,
    val onPri: Color,
    val sec: Color,
    val onSec: Color,
    val ter: Color,
    val onTer: Color
) {
    companion object {
        const val DEFAULT_HUE = 295f

        fun fromHue(rawHue: Float, isLight: Boolean): MusicTokens {
            val h = Oklch.normalizeHue(rawHue)
            val hTer = h + 70f
            return if (isLight) {
                MusicTokens(
                    hue = h,
                    isLight = true,
                    surface = Oklch.toColor(0.975f, 0.012f, h),
                    c1 = Oklch.toColor(0.94f, 0.028f, h),
                    c2 = Oklch.toColor(0.90f, 0.045f, h),
                    on = Oklch.toColor(0.21f, 0.035f, h),
                    on2 = Oklch.toColor(0.44f, 0.035f, h),
                    pri = Oklch.toColor(0.49f, 0.16f, h),
                    onPri = Oklch.toColor(0.99f, 0.005f, h),
                    sec = Oklch.toColor(0.87f, 0.072f, h),
                    onSec = Oklch.toColor(0.28f, 0.09f, h),
                    ter = Oklch.toColor(0.87f, 0.085f, hTer),
                    onTer = Oklch.toColor(0.30f, 0.09f, hTer)
                )
            } else {
                MusicTokens(
                    hue = h,
                    isLight = false,
                    surface = Oklch.toColor(0.165f, 0.022f, h),
                    c1 = Oklch.toColor(0.22f, 0.032f, h),
                    c2 = Oklch.toColor(0.28f, 0.045f, h),
                    on = Oklch.toColor(0.95f, 0.012f, h),
                    on2 = Oklch.toColor(0.76f, 0.03f, h),
                    pri = Oklch.toColor(0.82f, 0.11f, h),
                    onPri = Oklch.toColor(0.25f, 0.09f, h),
                    sec = Oklch.toColor(0.39f, 0.085f, h),
                    onSec = Oklch.toColor(0.93f, 0.045f, h),
                    ter = Oklch.toColor(0.83f, 0.10f, hTer),
                    onTer = Oklch.toColor(0.28f, 0.08f, hTer)
                )
            }
        }
    }
}
