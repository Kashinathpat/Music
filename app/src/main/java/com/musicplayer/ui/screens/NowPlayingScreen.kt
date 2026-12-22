package com.musicplayer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.musicplayer.MusicViewModel
import com.musicplayer.RepeatMode
import com.musicplayer.ui.components.AppIcons
import com.musicplayer.ui.components.CoverArtBox
import com.musicplayer.ui.components.MorphingPlayPauseButton
import com.musicplayer.ui.components.PingPongMarquee
import com.musicplayer.ui.components.PlainIconButton
import com.musicplayer.ui.components.SideTransportButton
import com.musicplayer.ui.components.WaveformSeekBar
import com.musicplayer.ui.components.fmtRemaining
import com.musicplayer.ui.components.fmtTime
import com.musicplayer.ui.theme.AppMotion
import com.musicplayer.ui.theme.AppType
import com.musicplayer.ui.theme.LocalMusicTokens
import com.musicplayer.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun NowPlayingScreen(
    viewModel: MusicViewModel,
    cover: ImageBitmap?,
    visualPosSec: Float,
    phase: Float,
    amp: Float,
    hideBigArt: Boolean,
    onScrubbingChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onOpenLyrics: () -> Unit,
    onBigArtBoundsChanged: (Rect) -> Unit,
    onPullTransformChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMusicTokens.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val song = viewModel.currentSong
    val durSec = song.dur.toFloat().coerceAtLeast(1f)
    val fraction = (visualPosSec / durSec).coerceIn(0f, 1f)

    // Pull-down to dismiss player
    val pullY = remember { Animatable(0f) }
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnPullChange by rememberUpdatedState(onPullTransformChanged)

    LaunchedEffect(pullY.value) {
        val py = pullY.value
        val pyDp = py / density.density
        val ty = py * 0.6f
        val sc = 1f - min(pyDp, 300f) / 2500f
        latestOnPullChange(ty, sc)
    }

    // Track-change staggered entrance animations
    val artEnterX = remember { Animatable(0f) }
    val artEnterRot = remember { Animatable(0f) }
    val artEnterAlpha = remember { Animatable(1f) }
    val titleEnterX = remember { Animatable(0f) }
    val titleEnterAlpha = remember { Animatable(1f) }
    val artistEnterX = remember { Animatable(0f) }
    val artistEnterAlpha = remember { Animatable(1f) }

    LaunchedEffect(viewModel.trackChangeTick) {
        val dir = viewModel.lastTrackDirection
        if (dir == 0 || reducedMotion) {
            artEnterX.snapTo(0f)
            artEnterRot.snapTo(0f)
            artEnterAlpha.snapTo(1f)
            titleEnterX.snapTo(0f)
            titleEnterAlpha.snapTo(1f)
            artistEnterX.snapTo(0f)
            artistEnterAlpha.snapTo(1f)
            viewModel.consumeTrackDirection()
            return@LaunchedEffect
        }
        val slide60Px = with(density) { 60.dp.toPx() }
        val artSlidePx = with(density) { 250.dp.toPx() }
        viewModel.consumeTrackDirection()

        launch {
            artEnterX.snapTo(dir * artSlidePx)
            artEnterX.animateTo(0f, AppMotion.softArtSlide())
        }
        launch {
            artEnterRot.snapTo(dir * 14f)
            artEnterRot.animateTo(0f, AppMotion.softArtSlide())
        }
        launch {
            artEnterAlpha.snapTo(0f)
            artEnterAlpha.animateTo(1f, AppMotion.softArtSlide())
        }
        launch {
            titleEnterX.snapTo(dir * slide60Px)
            titleEnterX.animateTo(0f, AppMotion.springSlow())
        }
        launch {
            titleEnterAlpha.snapTo(0f)
            titleEnterAlpha.animateTo(1f, AppMotion.springSlow())
        }
        launch {
            artistEnterX.snapTo(dir * slide60Px)
            artistEnterAlpha.snapTo(0f)
            delay(60)
            launch { artistEnterX.animateTo(0f, AppMotion.springSlow()) }
            artistEnterAlpha.animateTo(1f, AppMotion.springSlow())
        }
    }

    // Artwork play/pause scale
    val artPlayScale by animateFloatAsState(
        targetValue = if (viewModel.playing) 1f else 0.92f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.softArtScale(),
        label = "art_play_scale"
    )

    // Swipe artwork horizontally to change track
    var artDragX by remember { mutableFloatStateOf(0f) }
    val swipeOffsetAnim = remember { Animatable(0f) }
    var isSwipingArt by remember { mutableStateOf(false) }

    val hasLyrics = viewModel.currentLyrics.isNotEmpty()
    val lyricsLine = remember(viewModel.currentLyrics, viewModel.currentLyricsSynced, visualPosSec) {
        if (!hasLyrics) {
            null
        } else if (!viewModel.currentLyricsSynced) {
            viewModel.currentLyrics.firstOrNull()?.line ?: "♪"
        } else {
            var idx = -1
            for (i in viewModel.currentLyrics.indices) {
                if (visualPosSec >= viewModel.currentLyrics[i].t) idx = i
            }
            if (idx < 0) "♪" else viewModel.currentLyrics[idx].line.ifBlank { "♪" }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.surface)
            .pointerInput(Unit) { detectTapGestures { } }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        val pyDp = pullY.value / density.density
                        if (pyDp > 110f) {
                            latestOnClose()
                        } else if (pullY.value > 0f) {
                            scope.launch {
                                pullY.animateTo(0f, if (reducedMotion) tween(0) else AppMotion.springControls())
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            pullY.animateTo(0f, if (reducedMotion) tween(0) else AppMotion.springControls())
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        val next = (pullY.value + dragAmount).coerceAtLeast(0f)
                        if (next > 0f || pullY.value > 0f) {
                            change.consume()
                            scope.launch { pullY.snapTo(next) }
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 34.dp)
        ) {
            // Header (`phead`)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlainIconButton(
                    icon = AppIcons.Down,
                    contentDescription = "Close player",
                    tint = tokens.on,
                    onClick = onClose
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Playing from album",
                        style = AppType.playerFrom,
                        color = tokens.on2,
                        maxLines = 1
                    )
                    Text(
                        text = song.album,
                        style = AppType.playerAlbum,
                        color = tokens.on,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                PlainIconButton(
                    icon = AppIcons.Lyrics,
                    contentDescription = "Lyrics",
                    tint = tokens.on,
                    enabled = hasLyrics,
                    alpha = if (hasLyrics) 1f else 0.38f,
                    onClick = onOpenLyrics
                )
            }

            // Visualizer Halo + Circular Art (`stage` / `halo`)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val haloSize = min(348.dp, min(maxWidth, maxHeight))
                val artSize = haloSize * (228f / 348f)

                Box(
                    modifier = Modifier.size(haloSize),
                    contentAlignment = Alignment.Center
                ) {
                    SpikeRingVisualizer(
                        songIndex = viewModel.currentIdx,
                        phase = phase,
                        amp = amp,
                        color = tokens.on,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Soft primary-tinted glow behind the circular artwork
                    Box(
                        modifier = Modifier
                            .size(haloSize * 0.90f)
                            .background(
                                Brush.radialGradient(
                                    0.0f to tokens.pri.copy(alpha = 0.45f),
                                    0.62f to tokens.pri.copy(alpha = 0.22f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )

                    val liveDx = if (isSwipingArt) artDragX else swipeOffsetAnim.value

                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .onGloballyPositioned { onBigArtBoundsChanged(it.boundsInRoot()) }
                            .graphicsLayer {
                                alpha = if (hideBigArt) 0f else artEnterAlpha.value
                                scaleX = artPlayScale
                                scaleY = artPlayScale
                                translationX = liveDx * 0.8f + artEnterX.value
                                rotationZ = (liveDx / (25f * density.density)) + artEnterRot.value
                            }
                            .clip(CircleShape)
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        isSwipingArt = true
                                        artDragX = 0f
                                    },
                                    onDragEnd = {
                                        val dx = artDragX
                                        val thresholdPx = with(density) { 70.dp.toPx() }
                                        isSwipingArt = false
                                        if (abs(dx) > thresholdPx) {
                                            artDragX = 0f
                                            scope.launch { swipeOffsetAnim.snapTo(0f) }
                                            viewModel.advanceWithDirection(if (dx < 0f) 1 else -1)
                                        } else {
                                            artDragX = 0f
                                            scope.launch {
                                                swipeOffsetAnim.snapTo(dx)
                                                swipeOffsetAnim.animateTo(
                                                    0f,
                                                    if (reducedMotion) tween(0) else AppMotion.springControls()
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        val dx = artDragX
                                        isSwipingArt = false
                                        artDragX = 0f
                                        scope.launch {
                                            swipeOffsetAnim.snapTo(dx)
                                            swipeOffsetAnim.animateTo(0f, AppMotion.springControls())
                                        }
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        artDragX += dragAmount
                                    }
                                )
                            }
                    ) {
                        CoverArtBox(
                            cover = cover,
                            fallbackColor = tokens.c2,
                            contentDescription = song.title,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Metadata (fixed 66dp slot so nothing shifts on long titles/artists)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PingPongMarquee(
                    text = song.title,
                    style = AppType.playerTitle,
                    color = tokens.on,
                    fadeColor = tokens.surface,
                    centered = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .graphicsLayer {
                            translationX = titleEnterX.value
                            alpha = titleEnterAlpha.value
                        }
                )
                Spacer(modifier = Modifier.height(2.dp))
                PingPongMarquee(
                    text = song.artist,
                    style = AppType.playerArtist,
                    color = tokens.pri,
                    fadeColor = tokens.surface,
                    centered = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .graphicsLayer {
                            translationX = artistEnterX.value
                            alpha = artistEnterAlpha.value
                        }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fixed 52dp current lyric preview slot (kept blank when song has no embedded lyrics)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .then(
                        if (hasLyrics) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = onOpenLyrics
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (lyricsLine != null) {
                    AnimatedContent(
                        targetState = lyricsLine,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                (fadeIn(AppMotion.softEnter()) + slideInVertically(AppMotion.softEnter()) { with(density) { 12.dp.roundToPx() } }) togetherWith
                                    fadeOut(tween(150))
                            }
                        },
                        label = "now_lyric"
                    ) { lineText ->
                        Text(
                            text = lineText,
                            style = AppType.playerLyricPreview,
                            color = tokens.on,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 44-bar Waveform Seekbar + times
            WaveformSeekBar(
                fraction = fraction,
                songIndex = viewModel.currentIdx,
                phase = phase,
                amp = amp,
                activeColor = tokens.pri,
                durationSec = durSec,
                onSeek = { frac -> viewModel.seekTo(frac * durSec) },
                onScrubbingChange = onScrubbingChange
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = fmtTime(visualPosSec),
                    style = AppType.timeLabel,
                    color = tokens.on2
                )
                Text(
                    text = fmtRemaining(durSec - visualPosSec),
                    style = AppType.timeLabel,
                    color = tokens.on2
                )
            }

            // Transport row (`line1`, 96dp height) — scales down cleanly on 360dp phones so buttons never touch
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
                contentAlignment = Alignment.Center
            ) {
                val compact = maxWidth < 340.dp
                val sideSize = if (compact) 48.dp else 56.dp
                val heroSize = if (compact) 80.dp else 92.dp
                val heroIcon = if (compact) 36.dp else 42.dp
                val heroPlayingR = if (compact) 26.dp else 30.dp

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SideTransportButton(
                        icon = AppIcons.Shuffle,
                        contentDescription = "Shuffle",
                        selected = viewModel.shuffle,
                        size = sideSize,
                        onClick = { viewModel.toggleShuffle() }
                    )

                    SideTransportButton(
                        icon = AppIcons.Prev,
                        contentDescription = "Previous",
                        selected = false,
                        size = sideSize,
                        onClick = { viewModel.advanceWithDirection(-1) }
                    )

                    MorphingPlayPauseButton(
                        playing = viewModel.playing,
                        size = heroSize,
                        pausedRadius = heroSize * 0.5f,
                        playingRadius = heroPlayingR,
                        pressedRadius = 14.dp,
                        iconSize = heroIcon,
                        onClick = { viewModel.toggle() }
                    )

                    SideTransportButton(
                        icon = AppIcons.Next,
                        contentDescription = "Next",
                        selected = false,
                        size = sideSize,
                        onClick = { viewModel.advanceWithDirection(1) }
                    )

                    SideTransportButton(
                        icon = if (viewModel.repeat == RepeatMode.ONE) AppIcons.Repeat1 else AppIcons.Repeat,
                        contentDescription = when (viewModel.repeat) {
                            RepeatMode.OFF -> "Repeat off"
                            RepeatMode.ALL -> "Repeat all"
                            RepeatMode.ONE -> "Repeat one"
                        },
                        selected = viewModel.repeat != RepeatMode.OFF,
                        size = sideSize,
                        onClick = { viewModel.cycleRepeat() }
                    )
                }
            }
        }
    }
}

/**
 * 112-spike symmetrical radial visualizer matching `level()` and `drawViz()`
 * in music-player-redesign.html. Purely procedural — requires no RECORD_AUDIO permission.
 */
@Composable
private fun SpikeRingVisualizer(
    songIndex: Int,
    phase: Float,
    amp: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val scale = min(size.width, size.height) / 360f
        if (scale <= 0f) return@Canvas

        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = 128f * scale
        val ringR = 122f * scale
        val spikeCount = 112

        drawCircle(
            color = color.copy(alpha = 0.55f),
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(
                width = 2.5f * scale,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.01f, 7f * scale), 0f)
            )
        )

        val strokeW = 3f * scale
        val twoPi = (2.0 * PI).toFloat()
        val halfCount = spikeCount * 0.5f
        val ampFactor = 0.2f + 0.8f * amp
        val seed = songIndex.toFloat()

        for (i in 0 until spikeCount) {
            val x = min(i, spikeCount - i) / halfCount
            val wave = abs(
                sin(x * 11f + phase * 1.3f) * 0.5f +
                    sin(x * 29f - phase * 1.9f) * 0.3f +
                    sin(x * 5f + phase * 0.7f + seed) * 0.35f
            )
            val env = 0.55f + 0.45f * abs(sin(phase * 0.55f + x * 3f))
            val len = (3f + wave * env * 42f * ampFactor) * scale

            val angle = i.toFloat() / spikeCount * twoPi
            val sx = sin(angle)
            val cyDir = -cos(angle)

            drawLine(
                color = color,
                start = Offset(cx + r * sx, cy + r * cyDir),
                end = Offset(cx + (r + len) * sx, cy + (r + len) * cyDir),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}
