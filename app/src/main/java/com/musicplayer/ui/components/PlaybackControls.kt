package com.musicplayer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musicplayer.ui.theme.AppMotion
import com.musicplayer.ui.theme.LocalMusicTokens
import com.musicplayer.ui.theme.rememberReducedMotion
import kotlin.math.ceil

fun fmtTime(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

fun fmtRemaining(remainingSec: Float): String =
    "-" + fmtTime(ceil(remainingSec.coerceAtLeast(0f).toDouble()).toFloat())

/**
 * Plain transparent top-bar / inline icon button matching `.ib` in the prototype.
 */
@Composable
fun PlainIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    iconSize: Dp = 24.dp,
    enabled: Boolean = true,
    alpha: Float = 1f
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bgAlpha by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.14f else 0f,
        animationSpec = tween(150),
        label = "plain_ib_bg"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = bgAlpha))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Expressive morphing Play/Pause pill button used in mini player, Now Playing,
 * and Lyrics footer.
 */
@Composable
fun MorphingPlayPauseButton(
    playing: Boolean,
    size: Dp,
    pausedRadius: Dp,
    playingRadius: Dp,
    pressedRadius: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.88f,
    containerColor: Color = LocalMusicTokens.current.pri,
    contentColor: Color = LocalMusicTokens.current.onPri
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()

    val targetRadius = when {
        pressed -> pressedRadius
        playing -> playingRadius
        else -> pausedRadius
    }
    val radius by animateDpAsState(
        targetValue = targetRadius,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springControls(),
        label = "pp_radius"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springSnap(),
        label = "pp_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp)))
            .background(containerColor)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (playing) AppIcons.Pause else AppIcons.Play,
            contentDescription = if (playing) "Pause" else "Play",
            tint = contentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Secondary transport pill button (Shuffle, Prev, Next, Repeat) on Now Playing.
 * Active Shuffle/Repeat switches to tertiary (`ter` / `onTer`) with 18dp radius.
 */
@Composable
fun SideTransportButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    iconSize: Dp = 24.dp
) {
    val tokens = LocalMusicTokens.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()

    val targetRadius = when {
        pressed -> 14.dp
        selected -> 18.dp
        else -> size * 0.5f
    }
    val radius by animateDpAsState(
        targetValue = targetRadius,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springControls(),
        label = "side_radius"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springSnap(),
        label = "side_scale"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) tokens.ter else tokens.c2,
        animationSpec = tween(if (reducedMotion) 0 else 250),
        label = "side_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) tokens.onTer else tokens.on,
        animationSpec = tween(if (reducedMotion) 0 else 250),
        label = "side_fg"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp)))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * 3-bar equalizer overlay matching `.eq` in music-player-redesign.html:
 * 4dp wide, 3dp gap, 4dp..18dp alternating 900ms animation with delays 0 / -0.4s / -0.7s.
 */
@Composable
fun EqBars3(
    playing: Boolean,
    color: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val animate = playing && !reducedMotion

    val h0: Float
    val h1: Float
    val h2: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "eq3")
        val spec0 = infiniteRepeatable<Float>(
            animation = keyframes {
                durationMillis = 900
                4f at 0 using FastOutSlowInEasing
                18f at 450 using FastOutSlowInEasing
                9f at 900 using FastOutSlowInEasing
            },
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(0, StartOffsetType.FastForward)
        )
        val spec1 = infiniteRepeatable<Float>(
            animation = keyframes {
                durationMillis = 900
                4f at 0 using FastOutSlowInEasing
                18f at 450 using FastOutSlowInEasing
                9f at 900 using FastOutSlowInEasing
            },
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(400, StartOffsetType.FastForward)
        )
        val spec2 = infiniteRepeatable<Float>(
            animation = keyframes {
                durationMillis = 900
                4f at 0 using FastOutSlowInEasing
                18f at 450 using FastOutSlowInEasing
                9f at 900 using FastOutSlowInEasing
            },
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(700, StartOffsetType.FastForward)
        )
        h0 = transition.animateFloat(4f, 18f, spec0, label = "eq0").value
        h1 = transition.animateFloat(4f, 18f, spec1, label = "eq1").value
        h2 = transition.animateFloat(4f, 18f, spec2, label = "eq2").value
    } else {
        h0 = 4f
        h1 = 4f
        h2 = 4f
    }

    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(h0, h1, h2).forEach { barH ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(barH.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun CoverArtBox(
    cover: ImageBitmap?,
    fallbackColor: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    if (cover != null) {
        Image(
            bitmap = cover,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.background(fallbackColor))
    }
}
