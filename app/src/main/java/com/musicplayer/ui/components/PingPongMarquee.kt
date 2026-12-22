package com.musicplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.musicplayer.ui.theme.rememberReducedMotion

/**
 * Fixed-height single-line marquee that ping-pongs back and forth with holds
 * at each end, matching `.mq` / `fitMq()` in music-player-redesign.html.
 */
@Composable
fun PingPongMarquee(
    text: String,
    style: TextStyle,
    color: Color,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    centered: Boolean = false
) {
    val reducedMotion = rememberReducedMotion()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart
    ) {
        val maxWidthPx = constraints.maxWidth
        val measured = remember(text, style) {
            measurer.measure(
                text = text,
                style = style,
                maxLines = 1,
                softWrap = false,
                constraints = Constraints(maxWidth = Constraints.Infinity)
            )
        }
        val extraPx = (measured.size.width - maxWidthPx).toFloat()
        val overflows = extraPx > 1f && maxWidthPx > 0
        val shouldScroll = overflows && !reducedMotion

        val offsetX = remember(text, maxWidthPx) { Animatable(0f) }

        LaunchedEffect(text, extraPx, shouldScroll) {
            offsetX.snapTo(0f)
            if (!shouldScroll) return@LaunchedEffect

            val extraDp = extraPx / density.density
            val durationMs = (2400f + extraDp * 30f).toInt().coerceAtLeast(2400)
            val holdMs = 1200.coerceAtMost((durationMs * 0.45f).toInt())
            val travelPx = extraPx + with(density) { 18.dp.toPx() }

            offsetX.animateTo(
                targetValue = -travelPx,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        this.durationMillis = durationMs
                        0f at 0 using LinearEasing
                        0f at holdMs using LinearEasing
                        -travelPx at (durationMs - holdMs) using LinearEasing
                        -travelPx at durationMs using LinearEasing
                    },
                    repeatMode = RepeatMode.Reverse
                )
            )
        }

        val leftPadPx = if (shouldScroll) with(density) { 4.dp.toPx() } else 0f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds(),
            contentAlignment = if (shouldScroll) Alignment.CenterStart else if (centered) Alignment.Center else Alignment.CenterStart
        ) {
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = if (shouldScroll) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = if (shouldScroll) {
                    Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(
                                constraints.copy(maxWidth = Constraints.Infinity)
                            )
                            layout(constraints.maxWidth.coerceAtMost(placeable.width), placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .graphicsLayer {
                            translationX = offsetX.value + leftPadPx
                        }
                } else {
                    Modifier.padding(horizontal = 0.dp)
                }
            )
        }

        if (shouldScroll) {
            val fadeHeight = with(density) { measured.size.height.toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(14.dp)
                    .height(fadeHeight)
                    .background(
                        Brush.horizontalGradient(listOf(fadeColor, Color.Transparent))
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(18.dp)
                    .height(fadeHeight)
                    .background(
                        Brush.horizontalGradient(listOf(Color.Transparent, fadeColor))
                    )
            )
        }
    }
}
