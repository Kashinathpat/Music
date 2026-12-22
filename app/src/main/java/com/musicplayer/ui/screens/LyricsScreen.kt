package com.musicplayer.ui.screens

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.musicplayer.LyricLine
import com.musicplayer.MusicViewModel
import com.musicplayer.ui.components.AppIcons
import com.musicplayer.ui.components.MorphingPlayPauseButton
import com.musicplayer.ui.components.PingPongMarquee
import com.musicplayer.ui.components.PlainIconButton
import com.musicplayer.ui.components.WaveformSeekBar
import com.musicplayer.ui.theme.AppMotion
import com.musicplayer.ui.theme.AppType
import com.musicplayer.ui.theme.LocalMusicTokens
import com.musicplayer.ui.theme.rememberReducedMotion

@Composable
fun LyricsScreen(
    viewModel: MusicViewModel,
    visualPosSec: Float,
    phase: Float,
    amp: Float,
    onScrubbingChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMusicTokens.current
    val reducedMotion = rememberReducedMotion()
    val song = viewModel.currentSong
    val lines = viewModel.currentLyrics
    val isSynced = viewModel.currentLyricsSynced
    val durSec = song.dur.toFloat().coerceAtLeast(1f)
    val fraction = (visualPosSec / durSec).coerceIn(0f, 1f)

    val activeIndex = remember(lines, isSynced, visualPosSec) {
        if (!isSynced || lines.isEmpty()) {
            -1
        } else {
            var idx = -1
            for (i in lines.indices) {
                if (lines[i].line.isNotBlank() && visualPosSec >= lines[i].t) idx = i
            }
            idx
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex, isSynced) {
        if (isSynced && lines.isNotEmpty() && activeIndex >= 0 && !listState.isScrollInProgress) {
            val viewportH = listState.layoutInfo.viewportSize.height
            val targetOffset = if (viewportH > 0) -(viewportH * 0.30f).toInt() else -240
            if (reducedMotion) {
                listState.scrollToItem(activeIndex, targetOffset)
            } else {
                listState.animateScrollToItem(activeIndex, targetOffset)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.c1)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        // Header (`lhead`)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.c1)
                .statusBarsPadding()
                .padding(start = 26.dp, end = 18.dp, top = 8.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                PingPongMarquee(
                    text = song.title,
                    style = AppType.lyricsHeaderTitle,
                    color = tokens.on,
                    fadeColor = tokens.c1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                )
                Spacer(modifier = Modifier.height(1.dp))
                PingPongMarquee(
                    text = song.artist,
                    style = AppType.lyricsHeaderArtist,
                    color = tokens.pri,
                    fadeColor = tokens.c1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                )
            }

            PlainIconButton(
                icon = AppIcons.Close,
                contentDescription = "Close lyrics",
                tint = tokens.on,
                onClick = onClose
            )
        }

        // Scrollable lines with top/bottom solid-color fades (immune to DstIn glitches)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 26.dp,
                    end = 26.dp,
                    top = 120.dp,
                    bottom = 260.dp
                )
            ) {
                itemsIndexed(lines) { index, line ->
                    val isActive = isSynced && index == activeIndex
                    val isPast = isSynced && activeIndex >= 0 && index < activeIndex
                    val sweep = if (isActive) {
                        val window = if (index + 1 < lines.size) {
                            (lines[index + 1].t - line.t).coerceIn(1.5f, 10f)
                        } else {
                            8f
                        }
                        ((visualPosSec - line.t) / window).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    LyricLineItem(
                        line = line,
                        synced = isSynced,
                        isActive = isActive,
                        isPast = isPast,
                        sweepFraction = sweep,
                        onColor = tokens.on,
                        onClick = {
                            if (isSynced) {
                                viewModel.seekTo(line.t)
                                if (!viewModel.playing) viewModel.toggle()
                            }
                        }
                    )
                }
            }

            // Top fade overlay (~14% of lyrics viewport)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(
                        Brush.verticalGradient(listOf(tokens.c1, Color.Transparent))
                    )
            )

            // Bottom fade overlay (~20% of lyrics viewport)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, tokens.c1))
                    )
            )
        }

        // Floating pill footer (`lfoot`)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(41.dp))
                    .background(tokens.c2)
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MorphingPlayPauseButton(
                    playing = viewModel.playing,
                    size = 58.dp,
                    pausedRadius = 29.dp,
                    playingRadius = 18.dp,
                    pressedRadius = 14.dp,
                    iconSize = 24.dp,
                    onClick = { viewModel.toggle() }
                )

                Spacer(modifier = Modifier.width(8.dp))

                WaveformSeekBar(
                    fraction = fraction,
                    songIndex = viewModel.currentIdx,
                    phase = phase,
                    amp = amp,
                    activeColor = tokens.pri,
                    durationSec = durSec,
                    onSeek = { frac -> viewModel.seekTo(frac * durSec) },
                    onScrubbingChange = onScrubbingChange,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LyricLineItem(
    line: LyricLine,
    synced: Boolean,
    isActive: Boolean,
    isPast: Boolean,
    sweepFraction: Float,
    onColor: Color,
    onClick: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val targetScale = if (!synced || isActive) 1f else 0.86f
    val targetAlpha = when {
        !synced -> 0.9f
        isActive -> 1f
        isPast -> 0.22f
        else -> 0.34f
    }

    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springSlow(),
        label = "lyric_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(if (reducedMotion) 0 else 400),
        label = "lyric_alpha"
    )

    val blurModifier = if (synced && !isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(1.dp)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (synced) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(vertical = 13.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
                this.alpha = alpha
            }
            .then(blurModifier)
    ) {
        if (isActive && synced) {
            KaraokeSweepText(
                text = line.line,
                sweepFraction = sweepFraction,
                activeColor = onColor,
                dimColor = onColor.copy(alpha = 0.36f)
            )
        } else {
            Text(
                text = line.line,
                style = AppType.lyricLine,
                color = onColor
            )
        }
    }
}

/**
 * Draws the active lyric line with a left-to-right karaoke fill distributed
 * across each wrapped line's bounds (matching `background-clip: text` +
 * `-webkit-box-decoration-break: clone` in music-player-redesign.html).
 */
@Composable
private fun KaraokeSweepText(
    text: String,
    sweepFraction: Float,
    activeColor: Color,
    dimColor: Color
) {
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val sweepPath = remember { Path() }

    Box {
        Text(
            text = text,
            style = AppType.lyricLine,
            color = dimColor,
            onTextLayout = { layoutResult = it }
        )

        val clipModifier = Modifier.drawWithContent {
            val lr = layoutResult
            if (lr == null) {
                if (sweepFraction > 0f) drawContent()
                return@drawWithContent
            }
            val lineCount = lr.lineCount
            var totalWidth = 0f
            for (i in 0 until lineCount) {
                totalWidth += (lr.getLineRight(i) - lr.getLineLeft(i)).coerceAtLeast(0f)
            }
            var remaining = totalWidth * sweepFraction.coerceIn(0f, 1f)
            sweepPath.rewind()
            for (i in 0 until lineCount) {
                if (remaining <= 0f) break
                val l = lr.getLineLeft(i)
                val r = lr.getLineRight(i)
                val t = lr.getLineTop(i)
                val b = lr.getLineBottom(i)
                val lineW = (r - l).coerceAtLeast(0f)
                val drawW = remaining.coerceAtMost(lineW)
                sweepPath.addRect(androidx.compose.ui.geometry.Rect(l, t, l + drawW, b))
                remaining -= lineW
            }
            clipPath(sweepPath) {
                this@drawWithContent.drawContent()
            }
        }

        Text(
            text = text,
            style = AppType.lyricLine,
            color = activeColor,
            modifier = clipModifier
        )
    }
}
