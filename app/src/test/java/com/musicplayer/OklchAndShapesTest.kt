package com.musicplayer

import com.musicplayer.ui.theme.MorphShapes
import com.musicplayer.ui.theme.MusicTokens
import com.musicplayer.ui.theme.Oklch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OklchAndShapesTest {
    @Test
    fun shortestHueDelta_wrapsAcrossZero() {
        assertEquals(35f, Oklch.shortestHueDelta(350f, 25f), 0.001f)
        assertEquals(-35f, Oklch.shortestHueDelta(25f, 350f), 0.001f)
        assertEquals(0f, Oklch.shortestHueDelta(295f, 295f), 0.001f)
        assertEquals(10f, Oklch.shortestHueDelta(-5f, 5f), 0.001f)
    }

    @Test
    fun tokens_stayInValidSrgbRangeAcrossAllHues() {
        for (h in 0 until 360 step 15) {
            val dark = MusicTokens.fromHue(h.toFloat(), isLight = false)
            val light = MusicTokens.fromHue(h.toFloat(), isLight = true)
            listOf(
                dark.surface, dark.c1, dark.c2, dark.on, dark.on2,
                dark.pri, dark.onPri, dark.sec, dark.onSec, dark.ter, dark.onTer,
                light.surface, light.c1, light.c2, light.on, light.on2,
                light.pri, light.onPri, light.sec, light.onSec, light.ter, light.onTer
            ).forEach { color ->
                assertTrue(color.red in 0f..1f)
                assertTrue(color.green in 0f..1f)
                assertTrue(color.blue in 0f..1f)
            }
            // Light theme surface should always be brighter than dark theme surface
            assertTrue(light.surface.red > dark.surface.red)
        }
    }

    @Test
    fun morphShapes_haveUniformVertexCount() {
        val shapes = listOf(
            MorphShapes.circle,
            MorphShapes.squircle,
            MorphShapes.cookie9,
            MorphShapes.clover,
            MorphShapes.flower,
            MorphShapes.burst,
            MorphShapes.pent
        )
        shapes.forEach { radii ->
            assertEquals(MorphShapes.VERTEX_COUNT, radii.size)
            // Superellipse (squircle) reaches ~1.231 at 45°, fitting within sqrt(2) corner distance
            radii.forEach { r -> assertTrue("Unexpected radius $r", r > 0f && r <= 1.415f) }
        }
    }
}
