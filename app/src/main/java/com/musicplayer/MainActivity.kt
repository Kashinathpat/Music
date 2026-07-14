package com.musicplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            val viewModel = remember { MusicViewModel() }
            
            androidx.activity.compose.BackHandler(enabled = viewModel.sheet != null) {
                viewModel.sheet = null
            }
            androidx.activity.compose.BackHandler(enabled = viewModel.sheet == null && viewModel.npOpen) {
                viewModel.npOpen = false
            }

            val currentSong = viewModel.currentSong
            val activePalette = if (viewModel.dynamic && viewModel.started) {
                currentSong.palette
            } else {
                viewModel.songs[0].palette
            }

            val context = androidx.compose.ui.platform.LocalContext.current
            val permission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                android.Manifest.permission.READ_MEDIA_AUDIO
            } else {
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            }
            
            val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (isGranted) {
                    viewModel.loadLocalAudio(context)
                }
            }
            
            LaunchedEffect(Unit) {
                if (androidx.core.content.ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    viewModel.loadLocalAudio(context)
                } else {
                    launcher.launch(permission)
                }
            }

            // Pre-generate covers to prevent lag.
            // Keyed on stable song IDs (not the songs list) so palette updates,
            // which replace the list, do not wipe loaded thumbnails or restart loading.
            val songIds = viewModel.songs.map { it.id }

            val covers = remember { androidx.compose.runtime.mutableStateMapOf<String, ImageBitmap>() }
            remember(songIds) {
                viewModel.songs.forEach { song ->
                    if (song.id !in covers) {
                        covers[song.id] = CoverArtGenerator.generateCover(song)
                    }
                }
                songIds
            }

            LaunchedEffect(songIds) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val snapshot = viewModel.songs.toList()
                    for (song in snapshot) {
                        try {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                val songIdLong = song.id.toLongOrNull() ?: continue
                                val uri = android.content.ContentUris.withAppendedId(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songIdLong)
                                val size = android.util.Size(512, 512)
                                val bm = context.contentResolver.loadThumbnail(uri, size, null)
                                covers[song.id] = bm.asImageBitmap()

                                val p = androidx.palette.graphics.Palette.from(bm).generate()
                                val vibrant = p.getVibrantColor(android.graphics.Color.DKGRAY)
                                val darkVibrant = p.getDarkVibrantColor(android.graphics.Color.BLACK)
                                val lightVibrant = p.getLightVibrantColor(android.graphics.Color.LTGRAY)
                                val dominant = p.getDominantColor(android.graphics.Color.DKGRAY)

                                val hexVibrant = String.format("#%06X", 0xFFFFFF and vibrant)
                                val hexDarkVibrant = String.format("#%06X", 0xFFFFFF and darkVibrant)
                                val hexLightVibrant = String.format("#%06X", 0xFFFFFF and lightVibrant)

                                val baseHex = if (darkVibrant != android.graphics.Color.BLACK) hexDarkVibrant else "#0a0a0a"
                                val accentHex = if (vibrant != android.graphics.Color.DKGRAY) hexVibrant else hexLightVibrant
                                val accentInt = if (vibrant != android.graphics.Color.DKGRAY) vibrant else lightVibrant
                                val onAccentHex = if (androidx.core.graphics.ColorUtils.calculateLuminance(accentInt) > 0.4) "#101010" else "#ffffff"

                                val customPalette = MusicPalette(
                                    base = baseHex,
                                    accent = accentHex,
                                    onAccent = onAccentHex,
                                    accentSoft = hexLightVibrant,
                                    bg0 = baseHex,
                                    bg1 = "#000000",
                                    surface = String.format("#%06X", 0xFFFFFF and p.getDarkMutedColor(dominant)),
                                    text = "#ffffff",
                                    sub = "#b3b3b3"
                                )
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    viewModel.updateSongPalette(song.id, customPalette)
                                }
                            }
                        } catch (e: Exception) {
                            // Keep generative fallback
                        }
                    }
                }
            }

            MusicTheme(palette = activePalette) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    activePalette.getBg0Color(),
                                    activePalette.getBg1Color()
                                )
                            )
                        )
                ) {
                    // 1. Main Content Screens (Library or Settings)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                bottom = if (viewModel.started && viewModel.screen != "settings") 100.dp else WindowInsets.navigationBars
                                    .asPaddingValues()
                                    .calculateBottomPadding()
                            )
                    ) {
                        if (viewModel.screen == "songs") {
                            SongsScreen(
                                viewModel = viewModel,
                                covers = covers
                            )
                        } else {
                            SettingsScreen(
                                viewModel = viewModel
                            )
                        }
                    }

                    // 2. Mini Player (Docked above system gestures)
                    if (viewModel.started && viewModel.screen != "settings") {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 26.dp)
                        ) {
                            MiniPlayer(
                                song = currentSong,
                                cover = covers[currentSong.id]!!,
                                playing = viewModel.playing,
                                fraction = viewModel.progress / currentSong.dur.toFloat(),
                                onToggle = { viewModel.toggle() },
                                onNext = { viewModel.advance(1) },
                                onOpen = { viewModel.npOpen = true }
                            )
                        }
                    }

                    // 3. Now Playing Overlay Drawer
                    AnimatedVisibility(
                        visible = viewModel.npOpen,
                        enter = slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = tween(
                                durationMillis = 480,
                                easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
                            )
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { it },
                            animationSpec = tween(
                                durationMillis = 480,
                                easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
                            )
                        )
                    ) {
                        NowPlayingScreen(
                            viewModel = viewModel,
                            cover = covers[currentSong.id]!!
                        )
                    }

                    // 4. Lyrics Full-Screen Overlay Sheet
                    AnimatedVisibility(
                        visible = viewModel.sheet == "lyrics",
                        enter = fadeIn(animationSpec = tween(durationMillis = 350)),
                        exit = fadeOut(animationSpec = tween(durationMillis = 350))
                    ) {
                        LyricsSheet(
                            viewModel = viewModel,
                            cover = covers[currentSong.id]!!
                        )
                    }

                    // 5. Audio Sheet overlay
                    AnimatedVisibility(
                        visible = viewModel.sheet == "audio",
                        enter = fadeIn(animationSpec = tween(durationMillis = 350)),
                        exit = fadeOut(animationSpec = tween(durationMillis = 350))
                    ) {
                        AudioSheet(
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Shared Components
// ─────────────────────────────────────────────────────────────
@Composable
fun PressableBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = 0.95f,
    content: @Composable () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isPressed) scale else 1f,
        animationSpec = tween(durationMillis = 280, easing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.3f)),
        label = "press_scale"
    )

    Box(
        modifier = modifier
            .graphicsLayer(scaleX = animatedScale, scaleY = animatedScale)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                        onClick()
                    }
                )
            }
    ) {
        content()
    }
}

fun fmtTime(sec: Float): String {
    val totalSec = Math.max(0, sec.toInt())
    val m = totalSec / 60
    val s = totalSec % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

@Composable
fun EqBars(playing: Boolean, color: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "eq")
    
    // Explicit definitions for each heights animation to avoid calling @Composable inside non-inline lambdas
    val height0 = if (playing) infiniteTransition.animateFloat(
        initialValue = 4f, targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            initialStartOffset = StartOffset(offsetMillis = 0)
        ), label = "bar_0"
    ) else remember { mutableStateOf(4f) }

    val height1 = if (playing) infiniteTransition.animateFloat(
        initialValue = 4f, targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            initialStartOffset = StartOffset(offsetMillis = 130)
        ), label = "bar_1"
    ) else remember { mutableStateOf(4f) }

    val height2 = if (playing) infiniteTransition.animateFloat(
        initialValue = 4f, targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            initialStartOffset = StartOffset(offsetMillis = 260)
        ), label = "bar_2"
    ) else remember { mutableStateOf(4f) }

    val height3 = if (playing) infiniteTransition.animateFloat(
        initialValue = 4f, targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            initialStartOffset = StartOffset(offsetMillis = 390)
        ), label = "bar_3"
    ) else remember { mutableStateOf(4f) }

    val heights = listOf(height0, height1, height2, height3)

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(18.dp)
    ) {
        heights.forEach { heightVal ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(heightVal.value.dp)
                    .background(color, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
fun ProgressSlider(
    value: Float, // 0f to 1f
    accentColor: Color,
    textColor: Color,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableStateOf(0f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (widthPx > 0f) {
                        val fraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        onSeek(fraction)
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        if (widthPx > 0f) {
                            val fraction = (offset.x / widthPx).coerceIn(0f, 1f)
                            onSeek(fraction)
                        }
                    },
                    onDrag = { change, _ ->
                        if (widthPx > 0f) {
                            val fraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                            onSeek(fraction)
                        }
                    }
                )
            }
    ) {
        val width = size.width
        val height = size.height
        val midY = height / 2f
        val px = value * width

        // 1. Draw remaining track (straight line, right of thumb)
        if (px < width) {
            drawLine(
                color = textColor.copy(alpha = 0.22f),
                start = Offset(px + 6.dp.toPx(), midY),
                end = Offset(width, midY),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // 2. Draw played track (straight line, left of thumb)
        if (px > 0f) {
            drawLine(
                color = accentColor,
                start = Offset(0f, midY),
                end = Offset(px, midY),
                strokeWidth = 4.5f.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // 3. Draw thumb (capsule)
        val thumbW = 6.dp.toPx()
        val thumbH = 26.dp.toPx()
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(px - thumbW / 2f, midY - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
    }
}

// ─────────────────────────────────────────────────────────────
// Songs Library Screen
// ─────────────────────────────────────────────────────────────
@Composable
fun SongsScreen(
    viewModel: MusicViewModel,
    covers: Map<String, ImageBitmap>
) {
    val palette = LocalMusicPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 14.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp, start = 8.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "Library",
                fontSize = 44.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1.4).sp,
                color = palette.getTextColor(),
                lineHeight = 44.sp
            )

            PressableBox(
                onClick = { viewModel.screen = "settings" },
                modifier = Modifier.padding(top = 4.dp),
                scale = 0.88f
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(palette.getSurfaceColor(), RoundedCornerShape(14.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }

        // Shuffle & Play Action Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Shuffle Button
            Button(
                onClick = { viewModel.shuffleAll() },
                colors = ButtonDefaults.buttonColors(containerColor = palette.getAccentColor()),
                shape = RoundedCornerShape(17.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(17.dp),
                        clip = false,
                        ambientColor = palette.getAccentColor(),
                        spotColor = palette.getAccentColor()
                    ),
                contentPadding = PaddingValues(0.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = palette.getOnAccentColor(),
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Text(
                        text = "Shuffle all",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.getOnAccentColor()
                    )
                }
            }

            // Play Button
            PressableBox(
                onClick = { if (viewModel.songs.isNotEmpty()) viewModel.playSong(viewModel.songs[0].id) },
                scale = 0.92f
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .background(palette.getSurfaceColor(), RoundedCornerShape(17.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(17.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play first song",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Songs list
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(viewModel.songs) { index, song ->
                val isActive = viewModel.started && song.id == viewModel.currentSong.id
                val isPlaying = isActive && viewModel.playing

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isActive) palette.getSurfaceColor() else Color.Transparent)
                        .border(
                            1.dp,
                            if (isActive) Color.White.copy(alpha = 0.05f) else Color.Transparent,
                            RoundedCornerShape(22.dp)
                        )
                        .clickable { viewModel.playSong(song.id) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Cover thumbnail
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        Image(
                            bitmap = covers[song.id]!!,
                            contentDescription = song.album,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.42f)),
                                contentAlignment = Alignment.Center
                            ) {
                                EqBars(playing = isPlaying, color = Color.White)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    // Title & Artist
                    Column(
                        modifier = Modifier
                            .weight(1f)
                    ) {
                        Text(
                            text = song.title,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isActive) palette.getAccentSoftColor() else palette.getTextColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = song.artist,
                            fontSize = 13.5.sp,
                            color = palette.getSubColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Duration
                    Text(
                        text = fmtTime(song.dur.toFloat()),
                        fontSize = 12.5.sp,
                        color = palette.getSubColor(),
                        modifier = Modifier.padding(end = 2.dp)
                    )

                    // More button
                    IconButton(
                        onClick = { /* No action for now */ },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = palette.getSubColor(),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Mini Player Component
// ─────────────────────────────────────────────────────────────
@Composable
fun MiniPlayer(
    song: Song,
    cover: ImageBitmap,
    playing: Boolean,
    fraction: Float,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit
) {
    val palette = LocalMusicPalette.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .height(62.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.getSurfaceColor().copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
            .clickable { onOpen() }
            .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
            ) {
                Text(
                    text = song.title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.getTextColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    fontSize = 12.sp,
                    color = palette.getSubColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Play/Pause button
            PressableBox(
                onClick = onToggle,
                scale = 0.85f
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(palette.getAccentColor(), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Toggle play",
                        tint = palette.getOnAccentColor(),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Next button
            PressableBox(
                onClick = onNext,
                scale = 0.85f
            ) {
                Box(
                    modifier = Modifier.padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next song",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Tiny bottom progress line
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset(y = 5.dp)
                .height(2.5.dp)
                .background(palette.getTextColor().copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(palette.getAccentColor())
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Now Playing Fullscreen Screen
// ─────────────────────────────────────────────────────────────
@Composable
fun NowPlayingScreen(
    viewModel: MusicViewModel,
    cover: ImageBitmap
) {
    val palette = LocalMusicPalette.current
    val song = viewModel.currentSong

    // Backdrop animations
    val infiniteTransition = rememberInfiniteTransition(label = "backdrop")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1.4f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "scale"
    )
    val floatY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "artworkFloat"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.getBg1Color())
    ) {
        // Blurred backdrop (drifts softly)
        Image(
            bitmap = cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize(1.6f)
                .align(Alignment.Center)
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale
                )
                .graphicsLayer {
                    alpha = 0.45f
                }
                .blur(70.dp)
        )

        // Gradient overlay (cinematic fade)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.30f),
                            palette.getBg1Color().copy(alpha = 0.55f),
                            palette.getBg1Color()
                        ),
                        startY = 0f
                    )
                )
        )

        // Content layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 26.dp, end = 26.dp, top = 12.dp, bottom = 34.dp)
        ) {
            // Header Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PressableBox(
                    onClick = { viewModel.npOpen = false },
                    scale = 0.8f
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "PLAYING FROM ALBUM",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        color = palette.getSubColor()
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = song.album,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.getTextColor()
                    )
                }

                PressableBox(
                    onClick = { viewModel.sheet = "audio" },
                    scale = 0.8f
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Audio settings",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Big Artwork (Floats slightly)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .aspectRatio(1f)
                        .graphicsLayer { translationY = floatY.dp.toPx() }
                        .shadow(
                            elevation = 30.dp,
                            shape = RoundedCornerShape(34.dp),
                            clip = false,
                            ambientColor = palette.getAccentColor().copy(alpha = 0.6f),
                            spotColor = palette.getAccentColor().copy(alpha = 0.6f)
                        )
                        .clip(RoundedCornerShape(34.dp))
                ) {
                    Image(
                        bitmap = cover,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Song Metadata
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text(
                    text = song.title,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = palette.getTextColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 30.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song.artist,
                    fontSize = 15.5.sp,
                    color = palette.getAccentSoftColor(),
                    fontWeight = FontWeight.Medium
                )
            }

            // Synced lyric line
            val lyricsList = viewModel.currentLyrics
            var activeLyricIndex = 0
            for (i in lyricsList.indices) {
                if (viewModel.progress >= lyricsList[i].t) {
                    activeLyricIndex = i
                }
            }
            val activeLyricRaw = if (lyricsList.isNotEmpty()) lyricsList[activeLyricIndex].line else ""
            val activeLyric = if (activeLyricRaw.startsWith("[")) "♪" else activeLyricRaw

            if (lyricsList.isNotEmpty()) {
                PressableBox(
                    onClick = { viewModel.sheet = "lyrics" },
                    scale = 0.98f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = palette.getAccentSoftColor().copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = activeLyric,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.getAccentSoftColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Wavy progress slider
                ProgressSlider(
                    value = viewModel.progress / song.dur.toFloat(),
                    accentColor = palette.getAccentColor(),
                    textColor = palette.getTextColor(),
                    onSeek = { frac -> viewModel.seekTo(frac * song.dur) }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = fmtTime(viewModel.progress),
                        fontSize = 12.sp,
                        color = palette.getSubColor()
                    )
                    Text(
                        text = "-" + fmtTime((song.dur.toFloat() - viewModel.progress).coerceAtLeast(0f)),
                        fontSize = 12.sp,
                        color = palette.getSubColor()
                    )
                }

            // Transport controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle toggler
                PressableBox(
                    onClick = { viewModel.shuffle = !viewModel.shuffle },
                    scale = 0.85f
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (viewModel.shuffle) palette
                                    .getAccentColor()
                                    .copy(alpha = 0.16f) else Color.Transparent
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (viewModel.shuffle) palette.getAccentColor() else palette.getTextColor(),
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }

                // Prev button
                PressableBox(
                    onClick = { viewModel.advance(-1) },
                    scale = 0.85f
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Play / Pause shape morphing
                val playCornerRadius by animateDpAsState(
                    targetValue = if (viewModel.playing) 26.dp else 39.dp,
                    animationSpec = tween(
                        durationMillis = 420,
                        easing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.3f)
                    ),
                    label = "play_button_shape"
                )

                PressableBox(
                    onClick = { viewModel.toggle() },
                    scale = 0.9f
                ) {
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = RoundedCornerShape(playCornerRadius),
                                clip = false,
                                ambientColor = palette.getAccentColor(),
                                spotColor = palette.getAccentColor()
                            )
                            .clip(RoundedCornerShape(playCornerRadius))
                            .background(palette.getAccentColor()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (viewModel.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = palette.getOnAccentColor(),
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                // Next button
                PressableBox(
                    onClick = { viewModel.advance(1) },
                    scale = 0.85f
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Repeat cycling
                val repeatActive = viewModel.repeat != RepeatMode.OFF
                val repeatIcon = if (viewModel.repeat == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                }

                PressableBox(
                    onClick = { viewModel.cycleRepeat() },
                    scale = 0.85f
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (repeatActive) palette
                                    .getAccentColor()
                                    .copy(alpha = 0.16f) else Color.Transparent
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = repeatIcon,
                            contentDescription = "Repeat Mode",
                            tint = if (repeatActive) palette.getAccentColor() else palette.getTextColor(),
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Lyrics Full-Screen sheet
// ─────────────────────────────────────────────────────────────
@Composable
fun LyricsSheet(
    viewModel: MusicViewModel,
    cover: ImageBitmap
) {
    val palette = LocalMusicPalette.current
    val song = viewModel.currentSong
    val lyrics = viewModel.currentLyrics

    var activeIndex = 0
    for (i in lyrics.indices) {
        if (viewModel.progress >= lyrics[i].t) {
            activeIndex = i
        }
    }

    val listState = rememberLazyListState()

    // Smooth auto-scroll active lyric centered
    LaunchedEffect(activeIndex) {
        if (lyrics.isNotEmpty()) {
            listState.animateScrollToItem(index = activeIndex, scrollOffset = -220)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.getBg1Color())
    ) {
        // Blurred background cover
        Image(
            bitmap = cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize(1.6f)
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = 0.45f
                }
                .blur(70.dp)
        )

        // Gradient overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.getBg1Color(),
                            palette.getBg1Color().copy(alpha = 0.60f),
                            palette.getBg1Color().copy(alpha = 0.60f),
                            palette.getBg1Color()
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = song.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.getTextColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = song.artist,
                        fontSize = 13.sp,
                        color = palette.getAccentSoftColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                PressableBox(
                    onClick = { viewModel.sheet = null },
                    scale = 0.88f
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(palette.getTextColor().copy(alpha = 0.09f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = palette.getTextColor(),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Lyrics list (centered mask area)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black,
                                    Color.Black,
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    },
                contentPadding = PaddingValues(top = 100.dp, bottom = 300.dp)
            ) {
                itemsIndexed(lyrics) { index, line ->
                    val isActive = index == activeIndex
                    val isPast = index < activeIndex
                    val alpha = if (isActive) 1f else if (isPast) 0.32f else 0.24f
                    val scale = if (isActive) 1f else 0.97f

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                viewModel.seekTo(line.t + 0.2f)
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            }
                            .padding(horizontal = 26.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = line.line,
                            fontSize = if (isActive) 27.sp else 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            lineHeight = if (isActive) 32.sp else 26.sp,
                            color = palette.getTextColor().copy(alpha = alpha)
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Audio Equalizer & Speed Modal Sheet
// ─────────────────────────────────────────────────────────────
@Composable
fun AudioSheet(
    viewModel: MusicViewModel
) {
    val palette = LocalMusicPalette.current

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Overlay backdrop click to close
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    viewModel.sheet = null
                }
        )

        // Sheet body
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                .background(palette.getSurfaceColor().copy(alpha = 0.94f))
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
                )
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 40.dp)
                .clickable(enabled = false) {}
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(38.dp, 5.dp)
                    .clip(CircleShape)
                    .background(palette.getSubColor().copy(alpha = 0.5f))
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Playback speed section
            Text(
                text = "PLAYBACK SPEED",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = palette.getSubColor(),
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SPEEDS.forEach { s ->
                    val isSelected = viewModel.speed == s
                    val bg = if (isSelected) palette.getAccentColor() else palette.getTextColor().copy(alpha = 0.08f)
                    val tc = if (isSelected) palette.getOnAccentColor() else palette.getTextColor()

                    PressableBox(
                        onClick = { viewModel.speed = s },
                        scale = 0.92f,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${if (s % 1f == 0f) s.toInt() else s}x",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = tc
                            )
                        }
                    }
                }
            }

            // Equalizer title + preset switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EQUALIZER",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = palette.getSubColor()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Flat", "Bass", "Vocal", "Live").forEach { presetName ->
                        val isSelected = viewModel.preset == presetName
                        val bg = if (isSelected) palette.getAccentColor().copy(alpha = 0.20f) else Color.Transparent
                        val tc = if (isSelected) palette.getAccentColor() else palette.getSubColor()
                        val border = if (isSelected) Color.Transparent else palette.getTextColor().copy(alpha = 0.12f)

                        PressableBox(
                            onClick = { viewModel.applyPreset(presetName) },
                            scale = 0.92f
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .border(1.dp, border, RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = presetName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tc
                                )
                            }
                        }
                    }
                }
            }

            // 5-band slider graphics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.getTextColor().copy(alpha = 0.04f))
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                viewModel.bands.forEachIndexed { i, v ->
                    EqBand(
                        value = v,
                        label = EQ_HZ[i],
                        onValueChange = { nv -> viewModel.setBandValue(i, nv) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun EqBand(
    value: Float,
    label: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMusicPalette.current
    var isDragging by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Vertical track
        Box(
            modifier = Modifier
                .width(8.dp)
                .height(116.dp)
                .clip(CircleShape)
                .background(palette.getTextColor().copy(alpha = 0.12f))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newValue = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                        onValueChange(newValue)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onDrag = { change, _ ->
                            val newValue = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                            onValueChange(newValue)
                        }
                    )
                }
        ) {
            // Active slider line
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(value)
                    .background(palette.getAccentColor())
            )

            // Thumb circle
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-116 * value).dp + 8.dp)
                    .size(17.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(palette.getAccentColor())
                    .border(4.dp, palette.getBg1Color(), CircleShape)
            )
        }

        Text(
            text = label,
            fontSize = 11.sp,
            color = palette.getSubColor(),
            fontWeight = FontWeight.Normal
        )
    }
}

// ─────────────────────────────────────────────────────────────
// Settings Preferences Screen
// ─────────────────────────────────────────────────────────────
@Composable
fun SettingsScreen(
    viewModel: MusicViewModel
) {
    val palette = LocalMusicPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PressableBox(
                onClick = { viewModel.screen = "songs" },
                scale = 0.88f
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(palette.getSurfaceColor(), RoundedCornerShape(14.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.getTextColor(),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = "Settings",
                fontSize = 40.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1.2).sp,
                color = palette.getTextColor(),
                lineHeight = 40.sp
            )
        }

        // List Scroll Container
        LazyColumn(
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                SettingsGroup(label = "Appearance") {
                    SettingsRow(
                        icon = Icons.Rounded.Palette,
                        title = "Dynamic color",
                        sub = "Theme the app from album artwork",
                        trailing = {
                            MusicSwitch(
                                checked = viewModel.dynamic,
                                onCheckedChange = { viewModel.dynamic = it }
                            )
                        }
                    )
                    SettingsRow(
                        icon = Icons.Rounded.DarkMode,
                        title = "Theme",
                        sub = "Always dark",
                        trailing = { ChevronLabel("Dark") },
                        isLast = true
                    )
                }

                SettingsGroup(label = "About") {
                    SettingsRow(
                        icon = Icons.Rounded.Info,
                        title = "Version",
                        trailing = {
                            Text(
                                text = "3.0.1",
                                fontSize = 13.5.sp,
                                color = palette.getSubColor(),
                                fontWeight = FontWeight.Normal
                            )
                        },
                        isLast = true
                    )
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun SettingsGroup(
    label: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalMusicPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 22.dp)
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = palette.getAccentColor().copy(alpha = 0.85f),
            modifier = Modifier.padding(start = 8.dp, bottom = 9.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.getSurfaceColor())
                .border(1.dp, Color.White.copy(alpha = 0.04f), RoundedCornerShape(22.dp))
        ) {
            content()
        }
    }
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    sub: String? = null,
    trailing: @Composable () -> Unit,
    isLast: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalMusicPalette.current

    val rowContent = @Composable {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.getAccentColor().copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.getAccentColor(),
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(15.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.getTextColor()
                )
                if (sub != null) {
                    Text(
                        text = sub,
                        fontSize = 12.5.sp,
                        color = palette.getSubColor(),
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
            }

            trailing()
        }
    }

    if (onClick != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
        ) {
            rowContent()
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            rowContent()
        }
    }

    if (!isLast) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.getTextColor().copy(alpha = 0.07f))
        )
    }
}

@Composable
fun ChevronLabel(text: String) {
    val palette = LocalMusicPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = text,
            fontSize = 13.5.sp,
            color = palette.getSubColor(),
            fontWeight = FontWeight.Medium
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.getSubColor(),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun MusicSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalMusicPalette.current

    val thumbPosition by animateDpAsState(
        targetValue = if (checked) 24.dp else 4.dp,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "switch_thumb"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (checked) 22.dp else 16.dp,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "switch_thumb_width"
    )

    val trackColor = if (checked) palette.getAccentColor() else palette.getTextColor().copy(alpha = 0.16f)
    val borderColor = if (checked) palette.getAccentColor() else palette.getTextColor().copy(alpha = 0.26f)
    val thumbColor = if (checked) palette.getOnAccentColor() else palette.getTextColor().copy(alpha = 0.55f)

    Box(
        modifier = Modifier
            .size(52.dp, 32.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(2.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbPosition - 4.dp)
                .size(thumbWidth, if (checked) 22.dp else 16.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}
