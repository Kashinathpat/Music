package com.musicplayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.musicplayer.ui.components.CoverArtBox
import com.musicplayer.ui.screens.LibraryScreen
import com.musicplayer.ui.screens.LyricsScreen
import com.musicplayer.ui.screens.NowPlayingScreen
import com.musicplayer.ui.screens.SettingsScreen
import com.musicplayer.ui.theme.AppMotion
import com.musicplayer.ui.theme.AppType
import com.musicplayer.ui.theme.LocalMusicTokens
import com.musicplayer.ui.theme.MusicExpressiveTheme
import com.musicplayer.ui.theme.MusicTokens
import com.musicplayer.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val musicViewModel: MusicViewModel by viewModels()
    private val incomingIntent = mutableStateOf<Intent?>(null)
    private var intentConsumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        musicViewModel.loadPreferences(this)

        // getIntent() survives process death, so a restore would otherwise replay it
        intentConsumed = savedInstanceState?.getBoolean(KEY_INTENT_CONSUMED) == true
        if (!intentConsumed) {
            incomingIntent.value = intent
        }

        setContent {
            val viewModel = musicViewModel
            val pendingIntent by incomingIntent
            val context = LocalContext.current
            val view = LocalView.current

            BackHandler(enabled = viewModel.lyricsOpen) {
                viewModel.lyricsOpen = false
            }
            BackHandler(enabled = !viewModel.lyricsOpen && viewModel.npOpen) {
                viewModel.npOpen = false
            }
            BackHandler(enabled = !viewModel.lyricsOpen && !viewModel.npOpen && viewModel.screen == "settings") {
                viewModel.screen = "songs"
            }

            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            val launcher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { result ->
                when (result[permission]) {
                    true -> viewModel.loadLocalAudio(context)
                    false -> viewModel.onPermissionDenied()
                    null -> {}
                }
            }

            LaunchedEffect(Unit) {
                viewModel.connect(context)
                val toRequest = mutableListOf<String>()
                if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                    viewModel.loadLocalAudio(context)
                } else {
                    toRequest.add(permission)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (toRequest.isNotEmpty()) {
                    launcher.launch(toRequest.toTypedArray())
                }
            }

            // Rescan on resume (including when library already has songs) and watch MediaStore changes
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, context) {
                val mainHandler = Handler(Looper.getMainLooper())
                val pendingRescan = Runnable {
                    if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                        viewModel.loadLocalAudio(context)
                    }
                }
                val mediaObserver = object : ContentObserver(mainHandler) {
                    override fun onChange(selfChange: Boolean, uri: Uri?) {
                        mainHandler.removeCallbacks(pendingRescan)
                        mainHandler.postDelayed(pendingRescan, 600L)
                    }
                }
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME &&
                        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                    ) {
                        viewModel.loadLocalAudio(context)
                    }
                }
                context.contentResolver.registerContentObserver(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    true,
                    mediaObserver
                )
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    mainHandler.removeCallbacks(pendingRescan)
                    context.contentResolver.unregisterContentObserver(mediaObserver)
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(pendingIntent) {
                val uri = audioUriFrom(pendingIntent) ?: return@LaunchedEffect
                incomingIntent.value = null
                intentConsumed = true
                viewModel.playFromUri(context, uri)
            }

            val targetHue = if (viewModel.dynamic && viewModel.songs.isNotEmpty()) {
                viewModel.currentSong.palette.hue
            } else {
                MusicTokens.DEFAULT_HUE
            }

            MusicExpressiveTheme(
                targetHue = targetHue,
                themeMode = viewModel.themeMode
            ) {
                val tokens = LocalMusicTokens.current
                SideEffect {
                    val controller = WindowInsetsControllerCompat(window, view)
                    controller.isAppearanceLightStatusBars = tokens.isLight
                    controller.isAppearanceLightNavigationBars = tokens.isLight
                }

                MusicAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentConsumed = false
        incomingIntent.value = intent
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_INTENT_CONSUMED, intentConsumed)
    }
}

private const val KEY_INTENT_CONSUMED = "intent_consumed"

private fun audioUriFrom(intent: Intent?): Uri? {
    if (intent == null) return null
    return when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> {
            @Suppress("DEPRECATION")
            (intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)
        }
        else -> null
    }
}

@Composable
private fun rememberCover(viewModel: MusicViewModel, song: Song): ImageBitmap? {
    val context = LocalContext.current
    val cover = viewModel.covers[song.id]
    LaunchedEffect(song.id, cover == null) {
        if (cover == null) {
            viewModel.requestCover(context, song)
        }
    }
    return cover
}

@Composable
private fun MusicAppRoot(viewModel: MusicViewModel) {
    val tokens = LocalMusicTokens.current
    val density = LocalDensity.current
    val reducedMotion = rememberReducedMotion()

    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var miniBounds by remember { mutableStateOf(Rect.Zero) }
    var miniThumbBounds by remember { mutableStateOf(Rect.Zero) }
    var bigArtBounds by remember { mutableStateOf(Rect.Zero) }
    var pullTy by remember { mutableFloatStateOf(0f) }
    var pullScale by remember { mutableFloatStateOf(1f) }
    var scrubbing by remember { mutableStateOf(false) }

    // Shared frame-rate clock driving cookie rotation, 112-spike halo, waveform wave, and karaoke sweep
    var phase by remember { mutableFloatStateOf(0f) }
    var amp by remember { mutableFloatStateOf(if (viewModel.playing) 1f else 0f) }
    var turnDeg by remember { mutableFloatStateOf(0f) }
    var visualPosSec by remember { mutableFloatStateOf(viewModel.progress) }

    LaunchedEffect(viewModel.anchorPositionMs, viewModel.anchorRealtimeMs, viewModel.playing, scrubbing) {
        visualPosSec = viewModel.visualPositionSeconds()
    }

    LaunchedEffect(viewModel.playing, scrubbing, reducedMotion) {
        var lastNanos = 0L
        while (isActive) {
            val needTick = viewModel.playing ||
                amp > 0.005f ||
                (!reducedMotion && kotlin.math.abs(round(turnDeg / 90f) * 90f - turnDeg) > 0.25f)
            if (!needTick) break

            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos

                val targetAmp = if (viewModel.playing && !scrubbing) 1f else 0f
                amp += (targetAmp - amp) * min(1f, dt * 7f)

                if (!reducedMotion) {
                    if (viewModel.playing) {
                        phase += dt * 7f
                        turnDeg += dt * 12f
                    } else {
                        val snap = round(turnDeg / 90f) * 90f
                        turnDeg += (snap - turnDeg) * min(1f, dt * 6f)
                    }
                }
                visualPosSec = viewModel.visualPositionSeconds(SystemClock.elapsedRealtime())
            }
        }
        // Final settle sync
        val targetAmp = if (viewModel.playing && !scrubbing) 1f else 0f
        if (kotlin.math.abs(amp - targetAmp) <= 0.005f) amp = targetAmp
        if (!viewModel.playing && !reducedMotion) {
            turnDeg = round(turnDeg / 90f) * 90f
        }
    }

    // Layer animation controllers (0f = hidden, 1f = fully shown)
    val playerAnim = remember { Animatable(if (viewModel.npOpen) 1f else 0f) }
    var playerVisible by remember { mutableStateOf(viewModel.npOpen) }
    var playerOpening by remember { mutableStateOf(false) }

    val lyricsAnim = remember { Animatable(if (viewModel.lyricsOpen) 1f else 0f) }
    var lyricsVisible by remember { mutableStateOf(viewModel.lyricsOpen) }

    val settingsOpen = viewModel.screen == "settings"
    val settingsAnim = remember { Animatable(if (settingsOpen) 1f else 0f) }
    var settingsVisible by remember { mutableStateOf(settingsOpen) }

    LaunchedEffect(viewModel.npOpen, reducedMotion) {
        if (viewModel.npOpen) {
            playerVisible = true
            playerOpening = true
            pullTy = 0f
            pullScale = 1f
            if (reducedMotion) {
                playerAnim.snapTo(1f)
            } else {
                playerAnim.animateTo(1f, AppMotion.softTransition())
            }
        } else if (playerVisible) {
            playerOpening = false
            if (reducedMotion) {
                playerAnim.snapTo(0f)
            } else {
                playerAnim.animateTo(0f, tween(380, easing = AppMotion.EaseExit))
            }
            playerVisible = false
            pullTy = 0f
            pullScale = 1f
        }
    }

    LaunchedEffect(viewModel.lyricsOpen, reducedMotion) {
        if (viewModel.lyricsOpen) {
            lyricsVisible = true
            if (reducedMotion) {
                lyricsAnim.snapTo(1f)
            } else {
                lyricsAnim.animateTo(1f, tween(550, easing = AppMotion.EaseEmphasized))
            }
        } else if (lyricsVisible) {
            if (reducedMotion) {
                lyricsAnim.snapTo(0f)
            } else {
                lyricsAnim.animateTo(0f, tween(320, easing = AppMotion.EaseExit))
            }
            lyricsVisible = false
        }
    }

    LaunchedEffect(settingsOpen, reducedMotion) {
        if (settingsOpen) {
            settingsVisible = true
            if (reducedMotion) {
                settingsAnim.snapTo(1f)
            } else {
                settingsAnim.animateTo(1f, AppMotion.softEnter())
            }
        } else if (settingsVisible) {
            if (reducedMotion) {
                settingsAnim.snapTo(0f)
            } else {
                settingsAnim.animateTo(0f, tween(260, easing = AppMotion.EaseExit))
            }
            settingsVisible = false
        }
    }

    val canFlyArt = !reducedMotion &&
        miniThumbBounds.width > 0f &&
        bigArtBounds.width > 0f &&
        playerAnim.value > 0.001f &&
        playerAnim.value < 0.999f

    val currentSong = viewModel.currentSong
    val currentCover = rememberCover(viewModel, currentSong)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.surface)
            .onSizeChanged { rootSize = it }
    ) {
        // 1. Library Screen (base layer)
        LibraryScreen(
            viewModel = viewModel,
            turnDeg = turnDeg,
            hideMiniThumb = canFlyArt,
            onOpenSettings = { viewModel.screen = "settings" },
            onOpenPlayer = { if (viewModel.songs.isNotEmpty()) viewModel.npOpen = true },
            onMiniBoundsChanged = { miniBounds = it },
            onMiniThumbBoundsChanged = { miniThumbBounds = it },
            coverProvider = { song -> rememberCover(viewModel, song) }
        )

        // 2. Now Playing Overlay (clip-path expand/collapse from mini player pill)
        if (playerVisible) {
            val p = playerAnim.value.coerceIn(0f, 1.15f)
            val pc = p.coerceIn(0f, 1f)
            val fullW = rootSize.width.toFloat()
            val fullH = rootSize.height.toFloat()
            val hasMini = miniBounds.width > 0f && fullW > 0f && fullH > 0f
            val corner40 = with(density) { 40.dp.toPx() }
            val corner42 = with(density) { 42.dp.toPx() }
            val targetShape: Shape = if (hasMini && pc < 0.999f) {
                val startRect = miniBounds
                val left = startRect.left + (0f - startRect.left) * p
                val top = startRect.top + (0f - startRect.top) * p
                val right = startRect.right + (fullW - startRect.right) * p
                val bottom = startRect.bottom + (fullH - startRect.bottom) * p
                val cr = (corner40 + (corner42 - corner40) * p).coerceAtLeast(0f)
                RoundRectClipShape(
                    rect = Rect(left, top, right, bottom),
                    radiusPx = cr
                )
            } else {
                RoundedCornerShape(0.dp)
            }

            val playerAlpha = if (playerOpening) (0.4f + 0.6f * pc) else pc
            val tx = if (!playerOpening) pullTy * pc else pullTy
            val sc = if (!playerOpening) (1f + (pullScale - 1f) * pc) else pullScale

            val isAtRest = playerOpening && pc >= 0.999f && pullTy <= 0.5f && kotlin.math.abs(pullScale - 1f) < 0.001f
            val playerModifier = if (isAtRest) {
                Modifier
            } else {
                Modifier.graphicsLayer {
                    alpha = playerAlpha
                    translationY = tx
                    scaleX = sc
                    scaleY = sc
                    clip = true
                    shape = targetShape
                }
            }

            NowPlayingScreen(
                viewModel = viewModel,
                cover = currentCover,
                visualPosSec = visualPosSec,
                phase = phase,
                amp = amp,
                hideBigArt = canFlyArt,
                onScrubbingChange = { scrubbing = it },
                onClose = { viewModel.npOpen = false },
                onOpenLyrics = { if (viewModel.currentLyrics.isNotEmpty()) viewModel.lyricsOpen = true },
                onBigArtBoundsChanged = { rect ->
                    if (pullTy <= 0.5f && (playerOpening || playerAnim.value >= 0.999f)) {
                        bigArtBounds = rect
                    }
                },
                onPullTransformChanged = { ty, s ->
                    pullTy = ty
                    pullScale = s
                },
                modifier = playerModifier
            )
        }

        // 3. Flying Shared-Element Artwork between Mini Player thumb and Big Circle
        if (canFlyArt) {
            val p = playerAnim.value
            val left = miniThumbBounds.left + (bigArtBounds.left - miniThumbBounds.left) * p
            val top = miniThumbBounds.top + (bigArtBounds.top - miniThumbBounds.top) * p
            val width = miniThumbBounds.width + (bigArtBounds.width - miniThumbBounds.width) * p
            val height = miniThumbBounds.height + (bigArtBounds.height - miniThumbBounds.height) * p
            val wDp = with(density) { width.coerceAtLeast(0f).toDp() }
            val hDp = with(density) { height.coerceAtLeast(0f).toDp() }

            CoverArtBox(
                cover = currentCover,
                fallbackColor = tokens.c2,
                modifier = Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .size(width = wDp, height = hDp)
                    .clip(CircleShape)
            )
        }

        // 4. Lyrics Overlay (radial reveal from bottom-right / slide-scale exit)
        if (lyricsVisible) {
            val p = lyricsAnim.value.coerceIn(0f, 1f)
            val isOpening = viewModel.lyricsOpen
            val lyricsModifier = when {
                isOpening && p >= 0.999f -> Modifier
                isOpening -> Modifier.graphicsLayer {
                    clip = true
                    shape = CircularRevealShape(
                        originFractionX = 0.85f,
                        originFractionY = 0.92f,
                        fraction = p
                    )
                }
                else -> Modifier.graphicsLayer {
                    alpha = p
                    translationY = (1f - p) * rootSize.height * 0.6f
                    val s = 0.9f + 0.1f * p
                    scaleX = s
                    scaleY = s
                }
            }

            LyricsScreen(
                viewModel = viewModel,
                visualPosSec = visualPosSec,
                phase = phase,
                amp = amp,
                onScrubbingChange = { scrubbing = it },
                onClose = { viewModel.lyricsOpen = false },
                modifier = lyricsModifier
            )
        }

        // 5. Settings Overlay (horizontal slide + slight scale exit)
        if (settingsVisible) {
            val p = settingsAnim.value.coerceIn(0f, 1.15f)
            val pc = p.coerceIn(0f, 1f)
            val exitScale = if (settingsOpen) 1f else (0.92f + 0.08f * pc)
            val isSettingsAtRest = settingsOpen && pc >= 0.999f && kotlin.math.abs(p - 1f) < 0.001f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isSettingsAtRest) {
                            Modifier
                        } else {
                            Modifier.graphicsLayer {
                                alpha = pc
                                translationX = (1f - p) * rootSize.width * 0.30f
                                scaleX = exitScale
                                scaleY = exitScale
                            }
                        }
                    )
            ) {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.screen = "songs" }
                )
            }
        }

        // Open-file error toast
        if (viewModel.openFailed) {
            LaunchedEffect(viewModel.openFailed) {
                delay(4000)
                viewModel.clearOpenFailed()
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(tokens.c2)
                    .clickable { viewModel.clearOpenFailed() }
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "That file isn't in your library",
                    style = AppType.rowArtist,
                    color = tokens.on
                )
            }
        }
    }
}

private class RoundRectClipShape(
    private val rect: Rect,
    private val radiusPx: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = rect,
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            )
        }
        return Outline.Generic(path)
    }
}

private class CircularRevealShape(
    private val originFractionX: Float,
    private val originFractionY: Float,
    private val fraction: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val ox = size.width * originFractionX
        val oy = size.height * originFractionY
        val maxRadius = hypot(size.width, size.height)
        val r = (maxRadius * fraction).coerceAtLeast(0.1f)
        val path = Path().apply {
            addOval(Rect(center = Offset(ox, oy), radius = r))
        }
        return Outline.Generic(path)
    }
}
