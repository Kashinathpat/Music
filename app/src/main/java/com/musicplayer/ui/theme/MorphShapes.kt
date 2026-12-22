package com.musicplayer.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * 96-vertex polar shapes matching the HTML prototype so any pair can morph
 * smoothly vertex-by-vertex without extra geometry dependencies.
 */
object MorphShapes {
    const val VERTEX_COUNT = 96

    // Precomputed unit-circle cos/sin starting at -PI/2 (12 o'clock)
    private val cosTable = FloatArray(VERTEX_COUNT) { i ->
        cos(i.toDouble() / VERTEX_COUNT * 2.0 * PI - PI / 2.0).toFloat()
    }
    private val sinTable = FloatArray(VERTEX_COUNT) { i ->
        sin(i.toDouble() / VERTEX_COUNT * 2.0 * PI - PI / 2.0).toFloat()
    }

    private fun sample(fn: (Double) -> Double): FloatArray = FloatArray(VERTEX_COUNT) { i ->
        val t = i.toDouble() / VERTEX_COUNT * 2.0 * PI - PI / 2.0
        fn(t).toFloat()
    }

    private fun cookie(n: Int, a: Double): FloatArray = sample { t ->
        (1.0 + a * cos(n * (t + PI / 2.0))) / (1.0 + a)
    }

    val circle: FloatArray = sample { 1.0 }
    val squircle: FloatArray = sample { t ->
        (abs(cos(t)).pow(5.0) + abs(sin(t)).pow(5.0)).pow(-0.2)
    }
    val cookie9: FloatArray = cookie(9, 0.055)
    val clover: FloatArray = cookie(4, 0.14)
    val flower: FloatArray = cookie(7, 0.10)
    val burst: FloatArray = cookie(12, 0.08)
    val pent: FloatArray = cookie(5, 0.07)

    val scanCycle: List<FloatArray> = listOf(cookie9, clover, pent, burst, flower, squircle)

    fun staticShape(radii: FloatArray): Shape = PolygonRadiiShape(radii)

    fun morphShape(from: FloatArray, to: FloatArray, fraction: Float): Shape =
        MorphingPolygonShape(from, to, fraction)

    internal fun buildPath(out: Path, size: Size, radii: FloatArray, toRadii: FloatArray? = null, f: Float = 0f) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rx = size.width * 0.5f
        val ry = size.height * 0.5f
        out.rewind()
        for (i in 0 until VERTEX_COUNT) {
            val r = if (toRadii != null) {
                radii[i] + (toRadii[i] - radii[i]) * f
            } else {
                radii[i]
            }
            val x = cx + r * rx * cosTable[i]
            val y = cy + r * ry * sinTable[i]
            if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
        }
        out.close()
    }
}

private class PolygonRadiiShape(private val radii: FloatArray) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        MorphShapes.buildPath(path, size, radii)
        return Outline.Generic(path)
    }
}

private class MorphingPolygonShape(
    private val from: FloatArray,
    private val to: FloatArray,
    private val fraction: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        MorphShapes.buildPath(path, size, from, to, fraction)
        return Outline.Generic(path)
    }
}
