package com.musicplayer

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var playerListener: Player.Listener? = null

    override fun onCreate() {
        super.onCreate()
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
        }

        val session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .apply { if (sessionActivity != null) setSessionActivity(sessionActivity) }
            .setMediaButtonPreferences(buildMediaButtons(player))
            .build()

        val listener = object : Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                session.setMediaButtonPreferences(buildMediaButtons(player))
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                session.setMediaButtonPreferences(buildMediaButtons(player))
            }
        }
        player.addListener(listener)

        playerListener = listener
        mediaSession = session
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
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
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

        private val CMD_TOGGLE_SHUFFLE = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
        private val CMD_CYCLE_REPEAT = SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY)
    }
}
