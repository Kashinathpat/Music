package com.musicplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 44-bar animated waveform seekbar matching `draw(s, f)` in
 * music-player-redesign.html. Used in both Now Playing and the Lyrics footer.
 */
@Composable
fun WaveformSeekBar(
    fraction: Float,
    songIndex: Int,
    phase: Float,
    amp: Float,
    activeColor: Color,
    durationSec: Float,
    onSeek: (Float) -> Unit,
    onScrubbingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val barCount = 44
    var widthPx by remember { mutableFloatStateOf(0f) }

    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnScrubbing by rememberUpdatedState(onScrubbingChange)
    val latestDuration by rememberUpdatedState(durationSec)

    val safeFrac = fraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .semantics {
                contentDescription = "Seek"
                progressBarRangeInfo = ProgressBarRangeInfo(safeFrac, 0f..1f)
                setProgress { target ->
                    latestOnSeek(target.coerceIn(0f, 0.998f))
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (widthPx > 0f) {
                        val f = (offset.x / widthPx).coerceIn(0f, 0.998f)
                        latestOnSeek(f)
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        latestOnScrubbing(true)
                        if (widthPx > 0f) {
                            latestOnSeek((offset.x / widthPx).coerceIn(0f, 0.998f))
                        }
                    },
                    onDragEnd = { latestOnScrubbing(false) },
                    onDragCancel = { latestOnScrubbing(false) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (widthPx > 0f) {
                            latestOnSeek((change.position.x / widthPx).coerceIn(0f, 0.998f))
                        }
                    }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val slotW = w / barCount
        val gapPx = 3.dp.toPx()
        val insetPx = 1.dp.toPx()
        val barW = (slotW - gapPx).coerceAtLeast(1.dp.toPx())
        val baseMin = 6.dp.toPx()
        val baseSpan = (h - 22.dp.toPx()).coerceAtLeast(0f)
        val bumpBase = 7.dp.toPx()
        val bumpWave = 5.dp.toPx()
        val corner = CornerRadius(barW * 0.5f, barW * 0.5f)
        val seed = songIndex.toFloat()

        for (i in 0 until barCount) {
            val ratio = i.toFloat() / barCount
            val near = max(0f, 1f - abs(ratio - safeFrac) * 9f)
            var bh = baseMin + abs(sin(i * 1.7f + seed * 3f) * cos(i * 0.45f + seed)) * baseSpan
            bh += near * amp * (bumpBase + bumpWave * sin(phase * 1.6f + i))
            bh = bh.coerceIn(2.dp.toPx(), h)

            val x = i * slotW + insetPx
            val y = (h - bh) * 0.5f
            val alpha = if (ratio < safeFrac) 1f else 0.28f

            drawRoundRect(
                color = activeColor.copy(alpha = alpha),
                topLeft = Offset(x, y),
                size = Size(barW, bh),
                cornerRadius = corner
            )
        }
    }
}
