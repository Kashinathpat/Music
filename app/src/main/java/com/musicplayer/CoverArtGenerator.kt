package com.musicplayer

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlin.math.sin
import kotlin.random.Random

object CoverArtGenerator {
    private val noiseBitmap: Bitmap by lazy {
        val size = 128
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val random = java.util.Random()
        for (i in pixels.indices) {
            val v = random.nextInt(256)
            pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        bitmap
    }

    private fun hsv(h: Float, s: Float, v: Float, a: Int = 255): Int {
        val hueWrapped = ((h % 360f) + 360f) % 360f
        val c = android.graphics.Color.HSVToColor(floatArrayOf(hueWrapped, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
        return ColorUtils.setAlphaComponent(c, a.coerceIn(0, 255))
    }

    private fun hex(c: Int) = String.format("#%06X", 0xFFFFFF and c)

    private fun isLightAccent(accent: Int) = ColorUtils.calculateLuminance(accent) > 0.4

    private fun seedOf(title: String, artist: String) = (title + "|" + artist).hashCode()

    // Deterministic per title+artist, so cover art and UI theme always match
    fun generatePalette(title: String, artist: String): MusicPalette {
        val rnd = Random(seedOf(title, artist))
        val hue = rnd.nextFloat() * 360f
        val accentSat = 0.60f + rnd.nextFloat() * 0.25f
        val accent = hsv(hue, accentSat, 0.92f + rnd.nextFloat() * 0.08f)
        val onAccent = if (isLightAccent(accent)) hsv(hue, 0.85f, 0.14f) else hsv(hue, 0.06f, 0.98f)
        return MusicPalette(
            base = hex(hsv(hue, 0.45f, 0.08f)),
            accent = hex(accent),
            onAccent = hex(onAccent),
            accentSoft = hex(hsv(hue, 0.32f, 0.99f)),
            bg0 = hex(hsv(hue, 0.42f, 0.09f)),
            bg1 = hex(hsv(hue, 0.36f, 0.045f)),
            surface = hex(hsv(hue, 0.30f, 0.14f)),
            text = hex(hsv(hue, 0.06f, 0.97f)),
            sub = hex(hsv(hue, 0.14f, 0.62f)),
            hue = com.musicplayer.ui.theme.Oklch.hueOf(accent)
        )
    }

    fun generateCover(song: Song, size: Int = 640): ImageBitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rnd = Random(seedOf(song.title, song.artist))
        val s = size.toFloat()

        // Hue comes from the song's palette so cover and theme stay coherent
        val hsvArr = FloatArray(3)
        android.graphics.Color.colorToHSV(parseColor(song.palette.accent).toArgb(), hsvArr)
        val hue = hsvArr[0]

        val basePaint = Paint().apply {
            isAntiAlias = true
            shader = LinearGradient(
                0f, 0f,
                if (rnd.nextBoolean()) s else 0f, s,
                hsv(hue + rnd.nextFloat() * 20f - 10f, 0.50f, 0.13f),
                hsv(hue + rnd.nextFloat() * 40f - 20f, 0.55f, 0.04f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, s, s, basePaint)

        // screen blend keeps overlapping glows from blowing past white
        val spotPaint = Paint().apply {
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            style = Paint.Style.FILL
        }
        val hueOffsets = mutableListOf(0f, 25f + rnd.nextFloat() * 20f, -(25f + rnd.nextFloat() * 20f))
        if (rnd.nextFloat() < 0.35f) hueOffsets.add(180f + rnd.nextFloat() * 30f - 15f)
        for (offset in hueOffsets) {
            val cx = (0.12f + rnd.nextFloat() * 0.76f) * s
            val cy = (0.12f + rnd.nextFloat() * 0.76f) * s
            val r = (0.34f + rnd.nextFloat() * 0.30f) * s
            val alpha = if (offset >= 180f) 120 else 175 + rnd.nextInt(60)
            val color = hsv(hue + offset, 0.75f, 0.75f + rnd.nextFloat() * 0.2f, alpha)
            spotPaint.shader = RadialGradient(
                cx, cy, r,
                intArrayOf(color, android.graphics.Color.TRANSPARENT), null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, spotPaint)
        }

        val motifColor = hsv(hue, 0.28f, 1f)
        val motifPaint = Paint().apply {
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            color = motifColor
        }
        when (rnd.nextInt(6)) {
            0 -> { // concentric rings
                motifPaint.style = Paint.Style.STROKE
                motifPaint.strokeWidth = 0.005f * s
                val cx = (0.2f + rnd.nextFloat() * 0.6f) * s
                val cy = (0.2f + rnd.nextFloat() * 0.6f) * s
                val rings = 3 + rnd.nextInt(3)
                val baseR = (0.10f + rnd.nextFloat() * 0.08f) * s
                for (i in 0 until rings) {
                    motifPaint.alpha = 110 - i * 18
                    canvas.drawCircle(cx, cy, baseR + i * 0.085f * s, motifPaint)
                }
            }
            1 -> { // single large arc ring
                motifPaint.style = Paint.Style.STROKE
                motifPaint.strokeWidth = 0.006f * s
                motifPaint.alpha = 120
                canvas.drawCircle(
                    (0.25f + rnd.nextFloat() * 0.5f) * s,
                    (0.15f + rnd.nextFloat() * 0.35f) * s,
                    (0.24f + rnd.nextFloat() * 0.12f) * s,
                    motifPaint
                )
            }
            2 -> { // diagonal light beams
                motifPaint.style = Paint.Style.FILL
                canvas.save()
                canvas.rotate(-35f + rnd.nextFloat() * 70f, s / 2f, s / 2f)
                val beams = 2 + rnd.nextInt(2)
                for (i in 0 until beams) {
                    motifPaint.alpha = 26 + rnd.nextInt(22)
                    val x = (0.1f + rnd.nextFloat() * 0.7f) * s
                    val w = (0.05f + rnd.nextFloat() * 0.09f) * s
                    canvas.drawRect(x, -0.3f * s, x + w, 1.3f * s, motifPaint)
                }
                canvas.restore()
            }
            3 -> { // waveform bars
                motifPaint.style = Paint.Style.FILL
                val bars = 22
                val barW = 0.016f * s
                val gap = (s * 0.76f) / bars
                val startX = s * 0.12f
                val midY = (0.55f + rnd.nextFloat() * 0.25f) * s
                val phase = rnd.nextFloat() * 6.28f
                for (i in 0 until bars) {
                    motifPaint.alpha = 95
                    val t = sin(i * 0.55f + phase) * 0.5f + 0.5f
                    val h = (0.035f + t * 0.14f) * s
                    val x = startX + i * gap
                    canvas.drawRoundRect(RectF(x, midY - h, x + barW, midY + h), barW / 2f, barW / 2f, motifPaint)
                }
            }
            4 -> { // dot grid in a quadrant
                motifPaint.style = Paint.Style.FILL
                val originX = if (rnd.nextBoolean()) 0.14f else 0.60f
                val originY = if (rnd.nextBoolean()) 0.14f else 0.60f
                val step = 0.065f * s
                for (gx in 0 until 5) {
                    for (gy in 0 until 5) {
                        motifPaint.alpha = 70
                        canvas.drawCircle(originX * s + gx * step, originY * s + gy * step, 0.007f * s, motifPaint)
                    }
                }
            }
            else -> { // orbit: thin ring with a small moon on its rim
                motifPaint.style = Paint.Style.STROKE
                motifPaint.strokeWidth = 0.004f * s
                motifPaint.alpha = 110
                val cx = (0.3f + rnd.nextFloat() * 0.4f) * s
                val cy = (0.3f + rnd.nextFloat() * 0.4f) * s
                val r = (0.22f + rnd.nextFloat() * 0.14f) * s
                canvas.drawCircle(cx, cy, r, motifPaint)
                motifPaint.style = Paint.Style.FILL
                motifPaint.alpha = 200
                val angle = rnd.nextFloat() * 6.28f
                canvas.drawCircle(
                    cx + r * kotlin.math.cos(angle),
                    cy + r * sin(angle),
                    0.018f * s,
                    motifPaint
                )
            }
        }

        val vignettePaint = Paint().apply {
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            shader = RadialGradient(
                s / 2f, s / 2f, s * 0.72f,
                intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFF787882.toInt()),
                floatArrayOf(0f, 0.25f / 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, s, s, vignettePaint)

        val grainPaint = Paint().apply {
            isAntiAlias = true
            alpha = (0.05f * 255).toInt()
            xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            shader = BitmapShader(noiseBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
        canvas.drawRect(0f, 0f, s, s, grainPaint)

        return bitmap.asImageBitmap()
    }

    // Theme palette from real album artwork; null when the art has no usable colors
    fun paletteFromArtwork(bitmap: Bitmap): MusicPalette? {
        val p = Palette.from(bitmap).generate()
        val vibrant = p.getVibrantColor(android.graphics.Color.DKGRAY)
        val darkVibrant = p.getDarkVibrantColor(android.graphics.Color.BLACK)
        val lightVibrant = p.getLightVibrantColor(android.graphics.Color.LTGRAY)

        if (vibrant == android.graphics.Color.DKGRAY &&
            darkVibrant == android.graphics.Color.BLACK &&
            lightVibrant == android.graphics.Color.LTGRAY
        ) {
            return null
        }

        val baseInt = if (darkVibrant != android.graphics.Color.BLACK) darkVibrant else 0xFF0A0A0A.toInt()
        val accentInt = when {
            vibrant != android.graphics.Color.DKGRAY -> vibrant
            lightVibrant != android.graphics.Color.LTGRAY -> lightVibrant
            else -> darkVibrant // the null-check above guarantees this swatch exists
        }
        val accentSoftInt = if (lightVibrant != android.graphics.Color.LTGRAY) {
            lightVibrant
        } else {
            ColorUtils.blendARGB(accentInt, android.graphics.Color.WHITE, 0.55f)
        }
        val darkMuted = p.getDarkMutedColor(android.graphics.Color.TRANSPARENT)
        val surfaceInt = if (darkMuted != android.graphics.Color.TRANSPARENT) {
            darkMuted // never near-white, unlike the dominant color
        } else {
            ColorUtils.blendARGB(baseInt, android.graphics.Color.WHITE, 0.10f)
        }

        return MusicPalette(
            base = hex(baseInt),
            accent = hex(accentInt),
            onAccent = if (isLightAccent(accentInt)) "#101010" else "#ffffff",
            accentSoft = hex(accentSoftInt),
            bg0 = hex(baseInt),
            bg1 = "#000000",
            surface = hex(surfaceInt),
            text = "#ffffff",
            sub = "#b3b3b3",
            hue = com.musicplayer.ui.theme.Oklch.hueOf(accentInt)
        )
    }
}
