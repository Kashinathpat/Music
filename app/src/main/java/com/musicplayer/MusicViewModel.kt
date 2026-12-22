package com.musicplayer

import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class LibraryState {
    LOADING, READY, EMPTY, DENIED
}

class MusicViewModel : ViewModel() {
    var screen by mutableStateOf("songs") // "songs", "settings"
    var currentIdx by mutableIntStateOf(0)
    var playing by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var npOpen by mutableStateOf(false)
    var lyricsOpen by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(RepeatMode.OFF)
    var started by mutableStateOf(false)
    var libraryState by mutableStateOf(LibraryState.LOADING)

    // Preference settings
    var gapless by mutableStateOf(true)
    var autoplay by mutableStateOf(true)
    var dynamic by mutableStateOf(true)
    var themeMode by mutableStateOf(ThemeMode.DARK)
    var minDurationSec by mutableIntStateOf(0)
    var excludedFolders by mutableStateOf(setOf<String>())
    var availableFolders by mutableStateOf(listOf<AudioFolder>())
    var totalAudioCount by mutableIntStateOf(0)
    var mono by mutableStateOf(false)
    var wifiOnly by mutableStateOf(true)

    // Smooth visual playback clock anchors (updated on player callbacks & periodic sync)
    var anchorPositionMs by mutableLongStateOf(0L)
        private set
    var anchorRealtimeMs by mutableLongStateOf(SystemClock.elapsedRealtime())
        private set

    var scanning by mutableStateOf(false)
        private set

    val dummySong = Song("dummy", "Loading Library...", "Please wait", "", 1, MusicDatabase.DEFAULT_PALETTE)

    var songs by mutableStateOf(listOf<Song>())

    val currentSong: Song
        get() = songs.getOrNull(currentIdx) ?: dummySong

    // Lyrics already embedded in the playing file's ID3 tags; nothing is fetched
    private val lyricsCache = mutableMapOf<String, LyricsData>()
    var currentLyrics by mutableStateOf<List<LyricLine>>(emptyList())
        private set
    var currentLyricsSynced by mutableStateOf(false)
        private set

    val covers = mutableStateMapOf<String, ImageBitmap>()
    private val coverJobs = mutableSetOf<String>()
    private val coverOrder = ArrayDeque<String>()
    // Survives library rescans so artwork-derived themes are not regenerated away
    private val artworkPalettes = mutableMapOf<String, MusicPalette>()

    private var appContext: Context? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var playlistSynced = false
    private var pendingPlayId: String? = null
    private var pendingPlayOpensUi = false
    private var pendingRestorePositionMs = 0L
    private var scanInFlight = false
    private var rescanQueued = false
    private var consecutiveErrors = 0

    private fun updateAnchor(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        anchorPositionMs = clamped
        anchorRealtimeMs = SystemClock.elapsedRealtime()
        progress = clamped / 1000f
    }

    private fun syncFromPlayer(c: MediaController) {
        updateAnchor(c.currentPosition)
    }

    fun visualPositionSeconds(nowRealtimeMs: Long = SystemClock.elapsedRealtime()): Float {
        val base = if (playing) {
            anchorPositionMs + (nowRealtimeMs - anchorRealtimeMs).coerceAtLeast(0L)
        } else {
            anchorPositionMs
        }
        return (base / 1000f).coerceIn(0f, currentSong.dur.toFloat().coerceAtLeast(1f))
    }

    fun loadPreferences(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PlaybackStore.PREFS_NAME, Context.MODE_PRIVATE)
        dynamic = prefs.getBoolean(KEY_DYNAMIC, true)
        val savedMode = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name)
        themeMode = ThemeMode.entries.firstOrNull { it.name == savedMode } ?: ThemeMode.DARK

        val savedPlayback = PlaybackStore.load(ctx)
        shuffle = savedPlayback.shuffle
        repeat = savedPlayback.repeatMode

        val filter = PlaybackStore.loadFilter(ctx)
        minDurationSec = filter.minDurationSec
        excludedFolders = filter.excludedFolders
    }

    fun updateMinDuration(context: Context, seconds: Int) {
        val clamped = seconds.coerceAtLeast(0)
        if (minDurationSec == clamped) return
        minDurationSec = clamped
        PlaybackStore.saveMinDurationSec(context, clamped)
        if (AudioLibrary.hasReadAudioPermission(context)) {
            loadLocalAudio(context)
        }
    }

    fun toggleExcludedFolder(context: Context, folderPath: String) {
        val next = excludedFolders.toMutableSet().apply {
            if (!add(folderPath)) remove(folderPath)
        }.toSet()
        excludedFolders = next
        PlaybackStore.saveExcludedFolders(context, next)
        if (AudioLibrary.hasReadAudioPermission(context)) {
            loadLocalAudio(context)
        }
    }

    internal fun applyFilterForTest(filter: LibraryFilter, allSongs: List<Song>) {
        minDurationSec = filter.minDurationSec
        excludedFolders = filter.excludedFolders
        totalAudioCount = allSongs.size
        availableFolders = allSongs.groupBy { it.folder }
            .map { (path, list) -> AudioFolder(path, AudioLibrary.folderDisplayName(path), list.size) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.path })
        songs = AudioLibrary.applyFilter(allSongs, filter)
        libraryState = if (songs.isEmpty()) LibraryState.EMPTY else LibraryState.READY
    }

    internal fun applyRestoredState(saved: SavedPlaybackState) {
        shuffle = saved.shuffle
        repeat = saved.repeatMode
        if (pendingPlayId != null) return
        val target = PlaybackStore.resolveResumeTarget(songs, saved) ?: return
        currentIdx = target.index
        pendingRestorePositionMs = target.positionMs
        updateAnchor(target.positionMs)
        started = target.matchedSavedSong
    }

    fun updateDynamic(context: Context, enabled: Boolean) {
        dynamic = enabled
        context.applicationContext.getSharedPreferences(PlaybackStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    fun updateThemeMode(context: Context, mode: ThemeMode) {
        themeMode = mode
        context.applicationContext.getSharedPreferences(PlaybackStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    private val playerListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            refreshPlaying()
            controller?.let { syncFromPlayer(it) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            refreshPlaying()
            controller?.let { syncFromPlayer(it) }
            if (playbackState == Player.STATE_READY) {
                // Only a successful load clears the error counter; clearing on
                // transition would let the error-skip reset its own cap
                consecutiveErrors = 0
                refreshDuration()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val c = controller ?: return
            currentIdx = indexOfMediaId(mediaItem?.mediaId) ?: safeQueueIndex(c)
            syncFromPlayer(c)
            loadLyricsForCurrentSong()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            shuffle = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            repeat = PlaybackStore.repeatFromPlayerMode(repeatMode)
        }

        override fun onPlayerError(error: PlaybackException) {
            val c = controller ?: return
            // Skip unplayable files (deleted/corrupt), but stop after repeated failures
            consecutiveErrors++
            if (consecutiveErrors <= 5 && c.hasNextMediaItem()) {
                c.seekToNextMediaItem()
                c.prepare()
                c.play()
            }
        }
    }

    private fun refreshPlaying() {
        val c = controller ?: return
        playing = c.playWhenReady &&
            c.playbackState != Player.STATE_ENDED &&
            c.playbackState != Player.STATE_IDLE
    }

    // MediaStore sometimes reports 0 duration; trust the player once it knows better
    private fun refreshDuration() {
        val c = controller ?: return
        val durMs = c.duration
        if (durMs == C.TIME_UNSET) return
        val song = songs.getOrNull(currentIdx) ?: return
        if (song.id != c.currentMediaItem?.mediaId) return
        val sec = (durMs / 1000L).toInt().coerceAtLeast(1)
        if (song.dur != sec) {
            songs = songs.toMutableList().also { it[currentIdx] = song.copy(dur = sec) }
        }
    }

    private fun indexOfMediaId(mediaId: String?): Int? {
        if (mediaId == null) return null
        val i = songs.indexOfFirst { it.id == mediaId }
        return if (i >= 0) i else null
    }

    // Controller queue index clamped into the songs list range, for the rare
    // case where the playing mediaId is not in the scanned library
    private fun safeQueueIndex(c: MediaController): Int =
        c.currentMediaItemIndex.coerceIn(0, (songs.size - 1).coerceAtLeast(0))

    init {
        viewModelScope.launch {
            snapshotFlow { playing }.collectLatest { isPlaying ->
                while (isPlaying && isActive) {
                    controller?.let { if (playlistSynced) syncFromPlayer(it) }
                    delay(500)
                }
            }
        }
    }

    fun connect(context: Context) {
        if (controllerFuture != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(playerListener)
                syncPlaylist()
            } catch (e: Exception) {
                controllerFuture = null // allow a later retry
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun retryConnectIfNeeded() {
        if (controller == null && controllerFuture == null) {
            appContext?.let { connect(it) }
        }
    }

    private fun ensureSynced(): Boolean {
        syncPlaylist()
        return playlistSynced
    }

    private fun syncPlaylist() {
        val c = controller ?: return
        if (playlistSynced) return

        // A live session (e.g. service still playing after the app was closed)
        // is adopted, never replaced
        if (c.mediaItemCount > 0) {
            playlistSynced = true
            pendingRestorePositionMs = 0L
            shuffle = c.shuffleModeEnabled
            repeat = PlaybackStore.repeatFromPlayerMode(c.repeatMode)
            syncFromPlayer(c)
            started = true
            refreshPlaying()
            if (songs.isNotEmpty()) {
                reconcileQueue(c)
            } else {
                currentIdx = 0
            }
            playPending()
            loadLyricsForCurrentSong()
            return
        }

        val items = AudioLibrary.buildMediaItems(songs)
        if (items.isEmpty()) return
        val startPosMs = pendingRestorePositionMs
        pendingRestorePositionMs = 0L
        c.setMediaItems(items, currentIdx.coerceIn(0, items.size - 1), startPosMs)
        c.prepare()
        c.shuffleModeEnabled = shuffle
        c.repeatMode = PlaybackStore.repeatToPlayerMode(repeat)
        playlistSynced = true
        playPending()
        loadLyricsForCurrentSong()
    }

    // Aligns an adopted controller queue with the scanned library so that
    // index-based seeks stay valid, keeping playback alive when possible
    private fun reconcileQueue(c: MediaController) {
        val queueIds = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).mediaId }
        if (queueIds == songs.map { it.id }) {
            currentIdx = indexOfMediaId(c.currentMediaItem?.mediaId) ?: safeQueueIndex(c)
            return
        }
        val items = AudioLibrary.buildMediaItems(songs)
        if (items.isEmpty()) return
        val keepIdx = indexOfMediaId(c.currentMediaItem?.mediaId)
        if (keepIdx != null) {
            val wasPlaying = c.playWhenReady
            c.setMediaItems(items, keepIdx, c.currentPosition.coerceAtLeast(0L))
            c.prepare()
            c.playWhenReady = wasPlaying
            currentIdx = keepIdx
        } else {
            // The playing song is gone from the library; start over paused
            c.setMediaItems(items, 0, 0L)
            c.prepare()
            c.pause()
            currentIdx = 0
            updateAnchor(0L)
        }
        c.shuffleModeEnabled = shuffle
        c.repeatMode = PlaybackStore.repeatToPlayerMode(repeat)
    }

    private fun playPending() {
        val id = pendingPlayId ?: return
        val c = controller ?: return
        val i = indexOfMediaId(id) ?: return
        pendingPlayId = null
        currentIdx = i
        started = true
        if (pendingPlayOpensUi) {
            npOpen = true
            pendingPlayOpensUi = false
        }
        progress = 0f
        updateAnchor(0L)
        c.seekTo(i, 0L)
        c.play()
    }

    fun advance(dir: Int, auto: Boolean = false) {
        retryConnectIfNeeded()
        val c = controller ?: return
        if (!ensureSynced()) return
        val timeline = c.currentTimeline
        if (dir > 0) {
            if (c.hasNextMediaItem()) {
                c.seekToNextMediaItem()
            } else {
                // Wrap to the start of the active play order (shuffle-aware)
                val first = timeline.getFirstWindowIndex(c.shuffleModeEnabled)
                c.seekTo(if (first != C.INDEX_UNSET) first else 0, 0L)
            }
        } else {
            when {
                c.currentPosition > 3000L || c.mediaItemCount <= 1 -> c.seekTo(c.currentMediaItemIndex, 0L)
                c.hasPreviousMediaItem() -> c.seekToPreviousMediaItem()
                else -> {
                    val last = timeline.getLastWindowIndex(c.shuffleModeEnabled)
                    c.seekTo(if (last != C.INDEX_UNSET) last else c.mediaItemCount - 1, 0L)
                }
            }
        }
        syncFromPlayer(c)
    }

    var lastTrackDirection by mutableIntStateOf(0)
        private set

    var trackChangeTick by mutableIntStateOf(0)
        private set

    fun consumeTrackDirection() {
        lastTrackDirection = 0
    }

    fun playSong(id: String, open: Boolean = false) {
        retryConnectIfNeeded()
        val i = songs.indexOfFirst { it.id == id }
        if (i == -1) {
            pendingPlayId = id
            pendingPlayOpensUi = open
            return
        }
        val alreadyActive = started && i == currentIdx
        if (alreadyActive && !open) {
            npOpen = true
            return
        }
        currentIdx = i
        started = true
        if (open) {
            npOpen = true
        }
        val c = controller
        if (c == null || !ensureSynced()) {
            pendingPlayId = id
            pendingPlayOpensUi = open
            return
        }
        updateAnchor(0L)
        c.seekTo(i, 0L)
        c.play()
    }

    fun toggle() {
        retryConnectIfNeeded()
        val c = controller ?: return
        if (!ensureSynced()) return
        started = true
        when {
            c.playbackState == Player.STATE_ENDED -> {
                c.seekTo(0, 0L)
                c.play()
            }
            c.isPlaying -> c.pause()
            else -> c.play()
        }
    }

    fun toggleShuffle() {
        val next = !shuffle
        shuffle = next
        appContext?.let { PlaybackStore.saveShuffle(it, next) }
        controller?.shuffleModeEnabled = next
    }

    fun cycleRepeat() {
        val next = when (repeat) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        repeat = next
        appContext?.let { PlaybackStore.saveRepeat(it, next) }
        controller?.repeatMode = PlaybackStore.repeatToPlayerMode(next)
    }

    fun advanceWithDirection(dir: Int) {
        lastTrackDirection = dir
        trackChangeTick++
        advance(dir)
    }

    fun seekTo(seconds: Float) {
        val clamped = seconds.coerceIn(0f, currentSong.dur.toFloat())
        updateAnchor((clamped * 1000f).toLong())
        if (playlistSynced) {
            controller?.seekTo((clamped * 1000f).toLong())
        }
    }

    fun loadLocalAudio(context: Context, minVisualDurationMs: Long = 0L) {
        val ctx = context.applicationContext
        appContext = ctx
        if (scanInFlight) {
            rescanQueued = true
            return
        }
        scanInFlight = true
        val activeFilter = LibraryFilter(minDurationSec, excludedFolders)
        val startMs = SystemClock.elapsedRealtime()
        scanning = minVisualDurationMs > 0L
        viewModelScope.launch(Dispatchers.IO) {
            val scan = AudioLibrary.scanLibrary(ctx, activeFilter)
            if (minVisualDurationMs > 0L) {
                val elapsed = SystemClock.elapsedRealtime() - startMs
                if (elapsed < minVisualDurationMs) {
                    delay(minVisualDurationMs - elapsed)
                }
            }
            withContext(Dispatchers.Main) {
                scanInFlight = false
                scanning = false
                availableFolders = scan.folders
                totalAudioCount = scan.totalCount
                val audioList = scan.songs
                if (audioList.isEmpty()) {
                    // Scan ran with permission granted, so an empty result is
                    // authoritative even after a previous READY/DENIED state
                    songs = emptyList()
                    libraryState = LibraryState.EMPTY
                    pendingRestorePositionMs = 0L
                    if (playlistSynced) {
                        controller?.clearMediaItems()
                        playlistSynced = false
                    }
                    started = false
                    npOpen = false
                } else {
                    val updated = audioList.map { s -> artworkPalettes[s.id]?.let { s.copy(palette = it) } ?: s }
                    val unchanged = libraryState == LibraryState.READY &&
                        songs.size == updated.size &&
                        songs.indices.all { i ->
                            val a = songs[i]
                            val b = updated[i]
                            a.id == b.id && a.title == b.title && a.artist == b.artist &&
                                a.album == b.album && a.dur == b.dur && a.folder == b.folder
                        }
                    if (!unchanged) {
                        songs = updated
                    }
                    libraryState = LibraryState.READY
                    val c = controller
                    if (playlistSynced && c != null) {
                        if (!unchanged) reconcileQueue(c)
                    } else {
                        applyRestoredState(PlaybackStore.load(ctx))
                        syncPlaylist()
                    }
                    playPending()
                }
                if (rescanQueued) {
                    rescanQueued = false
                    loadLocalAudio(ctx)
                }
            }
        }
    }

    fun onPermissionDenied() {
        libraryState = LibraryState.DENIED
    }

    var openFailed by mutableStateOf(false)
        private set

    fun clearOpenFailed() {
        openFailed = false
    }

    fun playFromUri(context: Context, uri: Uri) {
        val ctx = context.applicationContext
        appContext = ctx
        openFailed = false
        viewModelScope.launch(Dispatchers.IO) {
            val mediaId = resolveMediaId(ctx, uri)
            withContext(Dispatchers.Main) {
                if (mediaId == null) {
                    openFailed = true
                    return@withContext
                }
                if (songs.any { it.id == mediaId }) {
                    playSong(mediaId, open = true)
                } else {
                    playSong(mediaId, open = true) // parks it; drained when the scan lands
                    loadLocalAudio(ctx)
                }
            }
        }
    }

    private fun resolveMediaId(context: Context, uri: Uri): String? {
        if (uri.authority == MediaStore.AUTHORITY) return uri.lastPathSegment
        return when (uri.scheme) {
            "content" -> queryDisplayName(context, uri)?.let {
                matchMediaId(context, MediaStore.Audio.Media.DISPLAY_NAME, it)
            }
            "file" -> uri.path?.let { matchMediaId(context, MediaStore.Audio.Media.DATA, it) }
            else -> null
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    } catch (e: Exception) {
        null
    }

    private fun matchMediaId(context: Context, column: String, value: String): String? = try {
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media._ID),
            "$column = ?",
            arrayOf(value),
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)).toString()
            } else {
                null
            }
        }
    } catch (e: Exception) {
        null
    }

    // Lazily loads real album art (or generates a cover) for a song the UI is
    // showing; extraction of the theme palette piggybacks on the same bitmap
    fun requestCover(context: Context, song: Song) {
        val id = song.id
        if (covers.containsKey(id) || !coverJobs.add(id)) return
        val ctx = context.applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            val real = loadRealArtwork(ctx, song)
            val image = real?.asImageBitmap() ?: CoverArtGenerator.generateCover(song, 512)
            val artworkPalette = real?.let { CoverArtGenerator.paletteFromArtwork(it) }
            withContext(Dispatchers.Main) {
                putCover(id, image)
                if (artworkPalette != null) {
                    artworkPalettes[id] = artworkPalette
                    updateSongPalette(id, artworkPalette)
                }
            }
        }
    }

    private fun loadRealArtwork(context: Context, song: Song): android.graphics.Bitmap? {
        val mediaId = song.id.toLongOrNull() ?: return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
                context.contentResolver.loadThumbnail(uri, Size(512, 512), null)
            } else {
                val uri = AudioLibrary.albumArtUri(song.albumId) ?: return null
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it)
                } ?: return null
                if (raw.width > 512) {
                    android.graphics.Bitmap.createScaledBitmap(raw, 512, 512 * raw.height / raw.width, true)
                } else {
                    raw
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun putCover(id: String, image: ImageBitmap) {
        covers[id] = image
        coverOrder.remove(id)
        coverOrder.addLast(id)
        while (coverOrder.size > 150) {
            val evict = coverOrder.removeFirst()
            if (evict == currentSong.id) {
                coverOrder.addLast(evict)
            } else {
                covers.remove(evict)
                coverJobs.remove(evict)
            }
        }
    }

    // Reads USLT/SYLT tags out of the playing file. Nothing is fetched -- a
    // song only has lyrics here if they were already embedded in the file.
    fun loadLyricsForCurrentSong() {
        val song = currentSong
        val mediaId = song.id.toLongOrNull()
        val context = appContext
        if (mediaId == null || context == null) {
            currentLyrics = emptyList()
            currentLyricsSynced = false
            return
        }
        lyricsCache[song.id]?.let {
            currentLyrics = it.lines
            currentLyricsSynced = it.synced
            return
        }
        currentLyrics = emptyList()
        currentLyricsSynced = false
        viewModelScope.launch(Dispatchers.IO) {
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
            val data = try {
                Id3LyricsReader.readData(context, uri) ?: LyricsData()
            } catch (e: Exception) {
                LyricsData()
            }
            withContext(Dispatchers.Main) {
                lyricsCache[song.id] = data
                if (currentSong.id == song.id) {
                    currentLyrics = data.lines
                    currentLyricsSynced = data.synced
                }
            }
        }
    }

    fun updateSongPalette(songId: String, newPalette: MusicPalette) {
        songs = songs.map {
            if (it.id == songId) {
                it.copy(palette = newPalette)
            } else {
                it
            }
        }
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onCleared()
    }

    companion object {
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
