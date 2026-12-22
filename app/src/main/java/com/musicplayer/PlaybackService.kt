package com.musicplayer

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var playerListener: Player.Listener? = null
    private var ioExecutor: ExecutorService? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var destroyed = false

    private val savePositionTick = object : Runnable {
        override fun run() {
            val player = mediaSession?.player ?: return
            if (player.isPlaying) {
                savePlaybackState(player)
                mainHandler.postDelayed(this, POSITION_SAVE_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        destroyed = false
        ioExecutor = Executors.newSingleThreadExecutor()

        val saved = PlaybackStore.load(this)
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // Restore shuffle and repeat before building notification buttons or attaching listeners
        player.shuffleModeEnabled = saved.shuffle
        player.repeatMode = PlaybackStore.repeatToPlayerMode(saved.repeatMode)

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val sessionActivity = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val base = super.onConnect(session, controller)
                val sessionCommands = base.availableSessionCommands.buildUpon()
                    .add(CMD_TOGGLE_SHUFFLE)
                    .add(CMD_CYCLE_REPEAT)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(base.availablePlayerCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                val p = session.player
                when (customCommand.customAction) {
                    ACTION_TOGGLE_SHUFFLE -> p.shuffleModeEnabled = !p.shuffleModeEnabled
                    ACTION_CYCLE_REPEAT -> p.repeatMode = when (p.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    else -> return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                }
                session.setMediaButtonPreferences(buildMediaButtons(p))
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }

            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                val executor = ioExecutor
                if (executor == null || destroyed) {
                    future.setException(IllegalStateException("PlaybackService unavailable"))
                    return future
                }
                val appCtx = applicationContext
                executor.execute {
                    val savedState = PlaybackStore.load(appCtx)
                    val songs = AudioLibrary.queryAudio(appCtx)
                    val items = AudioLibrary.buildMediaItems(songs)
                    val target = PlaybackStore.resolveResumeTarget(songs, savedState)
                    mainHandler.post {
                        val session = this@PlaybackService.mediaSession
                        if (destroyed || session == null) {
                            future.setException(IllegalStateException("PlaybackService destroyed"))
                            return@post
                        }
                        if (items.isEmpty() || target == null) {
                            future.setException(IllegalStateException("No audio available to resume"))
                            return@post
                        }
                        // Ensure shuffle & repeat match persisted choices before resuming playback
                        session.player.shuffleModeEnabled = savedState.shuffle
                        session.player.repeatMode = PlaybackStore.repeatToPlayerMode(savedState.repeatMode)
                        session.setMediaButtonPreferences(buildMediaButtons(session.player))
                        future.set(
                            MediaSession.MediaItemsWithStartPosition(
                                items,
                                target.index.coerceIn(0, items.lastIndex),
                                target.positionMs
                            )
                        )
                    }
                }
                return future
            }
        }

        val session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .apply { if (sessionActivity != null) setSessionActivity(sessionActivity) }
            .setMediaButtonPreferences(buildMediaButtons(player))
            .build()

        val listener = object : Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                PlaybackStore.saveShuffle(this@PlaybackService, shuffleModeEnabled)
                session.setMediaButtonPreferences(buildMediaButtons(player))
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                PlaybackStore.saveRepeat(
                    this@PlaybackService,
                    PlaybackStore.repeatFromPlayerMode(repeatMode)
                )
                session.setMediaButtonPreferences(buildMediaButtons(player))
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                savePlaybackState(player)
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                savePlaybackState(player)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                savePlaybackState(player)
                mainHandler.removeCallbacks(savePositionTick)
                if (isPlaying) {
                    mainHandler.postDelayed(savePositionTick, POSITION_SAVE_INTERVAL_MS)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                savePlaybackState(player)
            }
        }
        player.addListener(listener)

        playerListener = listener
        mediaSession = session
    }

    private fun savePlaybackState(player: Player) {
        if (player.mediaItemCount == 0) return
        val songId = player.currentMediaItem?.mediaId ?: return
        val positionMs = if (player.playbackState == Player.STATE_ENDED) {
            0L
        } else {
            player.currentPosition.coerceAtLeast(0L)
        }
        PlaybackStore.saveSnapshot(
            context = this,
            songId = songId,
            positionMs = positionMs,
            shuffle = player.shuffleModeEnabled,
            repeatMode = PlaybackStore.repeatFromPlayerMode(player.repeatMode)
        )
    }

    private fun buildMediaButtons(player: Player): List<CommandButton> {
        val shuffleOn = player.shuffleModeEnabled
        val shuffleButton = CommandButton.Builder(
            if (shuffleOn) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF
        )
            .setSessionCommand(CMD_TOGGLE_SHUFFLE)
            .setCustomIconResId(R.drawable.ic_ms_shuffle)
            .setDisplayName(if (shuffleOn) "Shuffle on" else "Shuffle off")
            .setEnabled(true)
            .build()

        val (repeatIcon, repeatRes, repeatLabel) = when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> Triple(
                CommandButton.ICON_REPEAT_ONE,
                R.drawable.ic_ms_repeat1,
                "Repeat one"
            )
            Player.REPEAT_MODE_ALL -> Triple(
                CommandButton.ICON_REPEAT_ALL,
                R.drawable.ic_ms_repeat,
                "Repeat all"
            )
            else -> Triple(
                CommandButton.ICON_REPEAT_OFF,
                R.drawable.ic_ms_repeat,
                "Repeat off"
            )
        }
        val repeatButton = CommandButton.Builder(repeatIcon)
            .setSessionCommand(CMD_CYCLE_REPEAT)
            .setCustomIconResId(repeatRes)
            .setDisplayName(repeatLabel)
            .setEnabled(true)
            .build()

        return listOf(shuffleButton, repeatButton)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        mediaSession?.player?.let { savePlaybackState(it) }
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        destroyed = true
        mainHandler.removeCallbacks(savePositionTick)
        ioExecutor?.shutdownNow()
        ioExecutor = null
        mediaSession?.run {
            savePlaybackState(player)
            playerListener?.let { player.removeListener(it) }
            player.release()
            release()
            mediaSession = null
        }
        playerListener = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_TOGGLE_SHUFFLE = "com.musicplayer.ACTION_TOGGLE_SHUFFLE"
        const val ACTION_CYCLE_REPEAT = "com.musicplayer.ACTION_CYCLE_REPEAT"
        private const val POSITION_SAVE_INTERVAL_MS = 5000L

        private val CMD_TOGGLE_SHUFFLE = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
        private val CMD_CYCLE_REPEAT = SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY)
    }
}
