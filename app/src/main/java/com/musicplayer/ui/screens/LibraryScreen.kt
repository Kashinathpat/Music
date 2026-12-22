package com.musicplayer.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.musicplayer.LibraryState
import com.musicplayer.MusicViewModel
import com.musicplayer.Song
import com.musicplayer.ui.components.AppIcons
import com.musicplayer.ui.components.CoverArtBox
import com.musicplayer.ui.components.EqBars3
import com.musicplayer.ui.components.MorphingPlayPauseButton
import com.musicplayer.ui.components.PingPongMarquee
import com.musicplayer.ui.components.PlainIconButton
import com.musicplayer.ui.components.SongInfoSheet
import com.musicplayer.ui.components.fmtTime
import com.musicplayer.ui.theme.AppMotion
import com.musicplayer.ui.theme.AppType
import com.musicplayer.ui.theme.LocalMusicTokens
import com.musicplayer.ui.theme.MorphShapes
import com.musicplayer.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

@Composable
fun LibraryScreen(
    viewModel: MusicViewModel,
    turnDeg: Float,
    hideMiniThumb: Boolean,
    onOpenSettings: () -> Unit,
    onOpenPlayer: () -> Unit,
    onMiniBoundsChanged: (Rect) -> Unit,
    onMiniThumbBoundsChanged: (Rect) -> Unit,
    coverProvider: @Composable (Song) -> ImageBitmap?
) {
    val tokens = LocalMusicTokens.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val headerScale by remember(density) {
        derivedStateOf {
            val scrollDp = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset / density.density
            } else {
                400f
            }
            max(0.75f, 1f - scrollDp / 400f)
        }
    }

    val topScrimAlpha by remember(density) {
        derivedStateOf {
            val scrollDp = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset / density.density
            } else {
                60f
            }
            (scrollDp / 60f).coerceIn(0f, 1f)
        }
    }

    val showMini = viewModel.started && viewModel.songs.isNotEmpty()
    var infoSong by remember { mutableStateOf<Song?>(null) }
    val filteredOut = viewModel.libraryState == LibraryState.EMPTY &&
        (viewModel.totalAudioCount > 0 || viewModel.minDurationSec > 0 || viewModel.excludedFolders.isNotEmpty())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.surface)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = statusTop,
                bottom = if (showMini) 130.dp + navBottom else 40.dp + navBottom
            ),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 15.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Library",
                        style = AppType.screenTitle,
                        color = tokens.on,
                        modifier = Modifier.graphicsLayer {
                            scaleX = headerScale
                            scaleY = headerScale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                    )

                    PlainIconButton(
                        icon = AppIcons.Settings,
                        contentDescription = "Settings",
                        tint = tokens.on,
                        onClick = onOpenSettings
                    )
                }
            }

            if (viewModel.songs.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillParentMaxHeight(0.80f),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyLibraryState(
                            libraryState = viewModel.libraryState,
                            scanning = viewModel.scanning,
                            filteredOut = filteredOut,
                            onScanAgain = {
                                viewModel.loadLocalAudio(context, minVisualDurationMs = 2240L)
                            },
                            onOpenAppSettings = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                context.startActivity(intent)
                            }
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = viewModel.songs,
                    key = { _, song -> song.id }
                ) { index, song ->
                    val isActive = viewModel.started && song.id == viewModel.currentSong.id
                    val isPlaying = isActive && viewModel.playing
                    val cover = coverProvider(song)

                    LibrarySongRow(
                        song = song,
                        cover = cover,
                        isFirst = index == 0,
                        isLast = index == viewModel.songs.lastIndex,
                        isActive = isActive,
                        isPlaying = isPlaying,
                        turnDeg = if (isActive) turnDeg else 0f,
                        onClick = {
                            if (isActive) {
                                onOpenPlayer()
                            } else {
                                viewModel.playSong(song.id, open = false)
                            }
                        },
                        onMoreClick = { infoSong = song }
                    )
                }
            }
        }

        // Subtle top fade scrim so scrolled song titles soften cleanly behind the status bar clock
        if (topScrimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusTop + 20.dp)
                    .graphicsLayer { alpha = topScrimAlpha }
                    .background(
                        Brush.verticalGradient(
                            0.0f to tokens.surface,
                            0.55f to tokens.surface.copy(alpha = 0.85f),
                            1.0f to Color.Transparent
                        )
                    )
            )
        }

        if (showMini) {
            val currentSong = viewModel.currentSong
            val currentCover = coverProvider(currentSong)
            MiniPlayerPill(
                song = currentSong,
                cover = currentCover,
                playing = viewModel.playing,
                turnDeg = turnDeg,
                hideThumb = hideMiniThumb,
                onToggle = { viewModel.toggle() },
                onNext = { viewModel.advanceWithDirection(1) },
                onOpen = onOpenPlayer,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 24.dp)
                    .onGloballyPositioned { onMiniBoundsChanged(it.boundsInRoot()) },
                onThumbBoundsChanged = onMiniThumbBoundsChanged
            )
        }

        val activeInfoSong = infoSong
        if (activeInfoSong != null) {
            SongInfoSheet(
                song = activeInfoSong,
                cover = coverProvider(activeInfoSong),
                onDismiss = { infoSong = null }
            )
        }
    }
}

@Composable
private fun LibrarySongRow(
    song: Song,
    cover: ImageBitmap?,
    isFirst: Boolean,
    isLast: Boolean,
    isActive: Boolean,
    isPlaying: Boolean,
    turnDeg: Float,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val tokens = LocalMusicTokens.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()

    val baseTop = if (isFirst) 28.dp else 6.dp
    val baseBottom = if (isLast) 28.dp else 6.dp

    val topRadius by animateDpAsState(
        targetValue = when {
            pressed -> 24.dp
            isActive -> 44.dp
            else -> baseTop
        },
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springRow(),
        label = "row_top_r"
    )
    val bottomRadius by animateDpAsState(
        targetValue = when {
            pressed -> 24.dp
            isActive -> 44.dp
            else -> baseBottom
        },
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springRow(),
        label = "row_bot_r"
    )
    val extraMargin by animateDpAsState(
        targetValue = if (isActive) 5.dp else 0.dp,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springRow(),
        label = "row_margin"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springRow(),
        label = "row_scale"
    )
    val bg by animateColorAsState(
        targetValue = if (isActive) tokens.sec else tokens.c1,
        animationSpec = tween(if (reducedMotion) 0 else 300),
        label = "row_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (isActive) tokens.onSec else tokens.on,
        animationSpec = tween(if (reducedMotion) 0 else 300),
        label = "row_fg"
    )
    val subFg by animateColorAsState(
        targetValue = if (isActive) tokens.onSec.copy(alpha = 0.8f) else tokens.on2,
        animationSpec = tween(if (reducedMotion) 0 else 300),
        label = "row_sub_fg"
    )
    val morphFrac by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springSlow(),
        label = "thumb_morph"
    )

    val rowShape = RoundedCornerShape(
        topStart = topRadius.coerceAtLeast(0.dp),
        topEnd = topRadius.coerceAtLeast(0.dp),
        bottomEnd = bottomRadius.coerceAtLeast(0.dp),
        bottomStart = bottomRadius.coerceAtLeast(0.dp)
    )
    val thumbShape = MorphShapes.morphShape(MorphShapes.squircle, MorphShapes.cookie9, morphFrac)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = extraMargin.coerceAtLeast(0.dp))
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(rowShape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(start = 11.dp, top = 11.dp, bottom = 11.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(58.dp),
            contentAlignment = Alignment.Center
        ) {
            // Rotate the cookie mask while counter-rotating the artwork inside so art stays upright
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = turnDeg }
                    .clip(thumbShape)
            ) {
                CoverArtBox(
                    cover = cover,
                    fallbackColor = tokens.c2,
                    contentDescription = song.album,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = -turnDeg }
                )

                if (isActive) {
                    // Subtle dark scrim keeps the white EQ bars readable on bright covers
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.36f))
                    )
                }
            }

            if (isActive) {
                EqBars3(
                    playing = isPlaying,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = AppType.rowTitle,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = song.artist,
                style = AppType.rowArtist,
                color = subFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = fmtTime(song.dur.toFloat()),
            style = AppType.rowDuration,
            color = subFg
        )

        Spacer(modifier = Modifier.width(2.dp))

        PlainIconButton(
            icon = AppIcons.MoreVert,
            contentDescription = "Song info for ${song.title}",
            tint = subFg,
            size = 38.dp,
            onClick = onMoreClick
        )
    }
}

@Composable
private fun MiniPlayerPill(
    song: Song,
    cover: ImageBitmap?,
    playing: Boolean,
    turnDeg: Float,
    hideThumb: Boolean,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit,
    onThumbBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMusicTokens.current
    val cookieShape = remember { MorphShapes.staticShape(MorphShapes.cookie9) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(40.dp),
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(40.dp))
            .background(tokens.c2)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onOpen
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .onGloballyPositioned { onThumbBoundsChanged(it.boundsInRoot()) }
                .graphicsLayer {
                    alpha = if (hideThumb) 0f else 1f
                    rotationZ = turnDeg
                }
                .clip(cookieShape)
        ) {
            CoverArtBox(
                cover = cover,
                fallbackColor = tokens.sec,
                contentDescription = song.album,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = -turnDeg }
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            PingPongMarquee(
                text = song.title,
                style = AppType.miniTitle,
                color = tokens.on,
                fadeColor = tokens.c2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            )
            PingPongMarquee(
                text = song.artist,
                style = AppType.miniArtist,
                color = tokens.on2,
                fadeColor = tokens.c2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        MorphingPlayPauseButton(
            playing = playing,
            size = 56.dp,
            pausedRadius = 28.dp,
            playingRadius = 18.dp,
            pressedRadius = 14.dp,
            iconSize = 24.dp,
            pressedScale = 0.92f,
            onClick = onToggle
        )

        Spacer(modifier = Modifier.width(4.dp))

        PlainIconButton(
            icon = AppIcons.Next,
            contentDescription = "Next",
            tint = tokens.on,
            size = 52.dp,
            onClick = onNext
        )
    }
}

@Composable
private fun EmptyLibraryState(
    libraryState: LibraryState,
    scanning: Boolean,
    filteredOut: Boolean,
    onScanAgain: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val tokens = LocalMusicTokens.current
    val reducedMotion = rememberReducedMotion()

    var prevShape by remember { mutableStateOf(MorphShapes.cookie9) }
    var targetShape by remember { mutableStateOf(MorphShapes.cookie9) }
    val morphAnim = remember { Animatable(1f) }
    var stepCount by remember { mutableIntStateOf(0) }

    val activeSpin = scanning || libraryState == LibraryState.LOADING
    LaunchedEffect(activeSpin, reducedMotion) {
        if (!activeSpin || reducedMotion) {
            if (targetShape !== MorphShapes.cookie9) {
                prevShape = targetShape
                targetShape = MorphShapes.cookie9
                morphAnim.snapTo(0f)
                morphAnim.animateTo(1f, AppMotion.springBadge())
            }
            return@LaunchedEffect
        }
        val cycle = MorphShapes.scanCycle
        while (true) {
            prevShape = targetShape
            targetShape = cycle[stepCount % cycle.size]
            stepCount++
            launch {
                morphAnim.snapTo(0f)
                morphAnim.animateTo(1f, AppMotion.springBadge())
            }
            delay(320)
        }
    }

    val blobRotation by animateFloatAsState(
        targetValue = stepCount * 60f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.softSpin(),
        label = "blob_rot"
    )

    val heading = when {
        libraryState == LibraryState.LOADING -> "Scanning your library"
        libraryState == LibraryState.DENIED -> "Music access needed"
        filteredOut -> "All audio is hidden"
        else -> "No music on this phone yet"
    }
    val body = when {
        libraryState == LibraryState.LOADING -> "Looking for audio files on this phone."
        libraryState == LibraryState.DENIED -> "Allow music access in Settings to see your songs."
        filteredOut -> "Adjust minimum length or excluded folders in Settings."
        else -> "Copy audio files to your phone, then scan again."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(200.dp)
                .graphicsLayer { rotationZ = blobRotation }
                .clip(MorphShapes.morphShape(prevShape, targetShape, morphAnim.value))
                .background(tokens.sec),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.Music,
                contentDescription = null,
                tint = tokens.onSec,
                modifier = Modifier
                    .size(80.dp)
                    .graphicsLayer { rotationZ = -blobRotation }
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = heading,
            style = AppType.emptyTitle,
            color = tokens.on,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = body,
            style = AppType.emptyBody,
            color = tokens.on2,
            textAlign = TextAlign.Center
        )

        if (libraryState != LibraryState.LOADING) {
            Spacer(modifier = Modifier.height(22.dp))

            val ctaLabel = when {
                libraryState == LibraryState.DENIED -> "Open settings"
                scanning -> "Scanning"
                else -> "Scan again"
            }
            val ctaEnabled = !scanning
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val ctaRadius by animateDpAsState(
                targetValue = if (pressed && ctaEnabled) 14.dp else 29.dp,
                animationSpec = if (reducedMotion) tween(0) else AppMotion.springSnap(),
                label = "cta_radius"
            )

            Row(
                modifier = Modifier
                    .height(58.dp)
                    .clip(RoundedCornerShape(ctaRadius.coerceAtLeast(0.dp)))
                    .background(tokens.pri.copy(alpha = if (ctaEnabled) 1f else 0.7f))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = ctaEnabled,
                        role = Role.Button,
                        onClick = if (libraryState == LibraryState.DENIED) onOpenAppSettings else onScanAgain
                    )
                    .padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (libraryState == LibraryState.DENIED) AppIcons.Settings else AppIcons.Refresh,
                    contentDescription = null,
                    tint = tokens.onPri,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = ctaLabel,
                    style = AppType.ctaLabel,
                    color = tokens.onPri
                )
            }
        }
    }
}
