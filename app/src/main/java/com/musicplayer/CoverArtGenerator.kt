package com.musicplayer

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Random

object CoverArtGenerator {
    private val noiseBitmap: Bitmap by lazy {
        val size = 128
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val random = Random()
        for (i in pixels.indices) {
            val v = random.nextInt(256)
            // ARGB_8888 format
            pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        bitmap
    }

    fun generateCover(song: Song, size: Int = 640): ImageBitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { isAntiAlias = true }

        // 1. Fill base dark color
        paint.color = android.graphics.Color.parseColor(song.palette.base)
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

        // 2. Draw spots with SCREEN blend mode
        val spotPaint = Paint().apply {
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            style = Paint.Style.FILL
        }

        for (spot in song.spots) {
            val cx = spot.x * size
            val cy = spot.y * size
            val r = spot.r * size
            
            val baseColor = android.graphics.Color.parseColor(spot.color)
            // Fade gradient from baseColor at center to transparent at outer radius
            val colors = intArrayOf(baseColor, android.graphics.Color.TRANSPARENT)
            
            spotPaint.shader = RadialGradient(
                cx, cy, r,
                colors, null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, spotPaint)
        }

        // 3. Draw geometric motif
        when (song.motif) {
            MotifType.ARC_S1 -> {
                val motifPaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = 0.006f * size
                    color = android.graphics.Color.parseColor("#809af3e0") // ~50% opacity of accentSoft
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                }
                canvas.drawCircle(0.32f * size, 0.34f * size, 0.30f * size, motifPaint)
            }
            MotifType.ARC_S3 -> {
                val motifPaint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeWidth = 0.005f * size
                    color = android.graphics.Color.parseColor("#73ffd6a0") // ~45% opacity of accentSoft
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                }
                canvas.drawCircle(0.5f * size, 0.2f * size, 0.26f * size, motifPaint)
            }
            MotifType.NONE -> { /* No motif */ }
        }

        // 4. Soft vignette for depth (MULTIPLY blend mode)
        val vignettePaint = Paint().apply {
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            shader = RadialGradient(
                size / 2f,
                size / 2f,
                size * 0.72f,
                intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFF787882.toInt()),
                floatArrayOf(0f, 0.25f / 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), vignettePaint)

        // 5. Film grain (OVERLAY blend mode at 5% alpha)
        val grainPaint = Paint().apply {
            isAntiAlias = true
            alpha = (0.05f * 255).toInt()
            xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            shader = BitmapShader(noiseBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), grainPaint)

        return bitmap.asImageBitmap()
    }
}
