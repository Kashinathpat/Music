package com.musicplayer

import android.content.Context
import androidx.media3.common.Player

data class SavedPlaybackState(
    val songId: String? = null,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF
)

data class ResumeTarget(
    val index: Int,
    val positionMs: Long,
    val matchedSavedSong: Boolean
)

/**
 * Shared persistence for playback resumption across cold starts and
 * Media3 headset/Bluetooth restarts. Uses the existing `music_prefs` store.
 */
object PlaybackStore {
    const val PREFS_NAME = "music_prefs"
    private const val KEY_LAST_SONG_ID = "last_song_id"
    private const val KEY_LAST_POSITION_MS = "last_position_ms"
    private const val KEY_SHUFFLE = "shuffle_enabled"
    private const val KEY_REPEAT = "repeat_mode"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): SavedPlaybackState {
        val p = prefs(context)
        val songId = p.getString(KEY_LAST_SONG_ID, null)?.takeIf { it.isNotBlank() }
        val posMs = p.getLong(KEY_LAST_POSITION_MS, 0L).coerceAtLeast(0L)
        val shuffle = p.getBoolean(KEY_SHUFFLE, false)
        val repeatName = p.getString(KEY_REPEAT, RepeatMode.OFF.name)
        val repeat = RepeatMode.entries.firstOrNull { it.name == repeatName } ?: RepeatMode.OFF
        return SavedPlaybackState(
            songId = songId,
            positionMs = posMs,
            shuffle = shuffle,
            repeatMode = repeat
        )
    }

    fun saveTrackAndPosition(context: Context, songId: String, positionMs: Long) {
        if (songId.isBlank()) return
        prefs(context).edit()
            .putString(KEY_LAST_SONG_ID, songId)
            .putLong(KEY_LAST_POSITION_MS, positionMs.coerceAtLeast(0L))
            .apply()
    }

    fun saveShuffle(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_SHUFFLE, enabled)
            .apply()
    }

    fun saveRepeat(context: Context, mode: RepeatMode) {
        prefs(context).edit()
            .putString(KEY_REPEAT, mode.name)
            .apply()
    }

    fun saveSnapshot(
        context: Context,
        songId: String?,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode
    ) {
        val editor = prefs(context).edit()
            .putBoolean(KEY_SHUFFLE, shuffle)
            .putString(KEY_REPEAT, repeatMode.name)
        if (!songId.isNullOrBlank()) {
            editor
                .putString(KEY_LAST_SONG_ID, songId)
                .putLong(KEY_LAST_POSITION_MS, positionMs.coerceAtLeast(0L))
        }
        editor.apply()
    }

    fun repeatToPlayerMode(mode: RepeatMode): Int = when (mode) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    fun repeatFromPlayerMode(mode: Int): RepeatMode = when (mode) {
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        else -> RepeatMode.OFF
    }

    fun clampRestorePosition(positionMs: Long, durationSec: Int): Long {
        val nonNegative = positionMs.coerceAtLeast(0L)
        return if (durationSec > 1) {
            nonNegative.coerceAtMost(durationSec.toLong() * 1000L)
        } else {
            nonNegative
        }
    }

    fun resolveResumeTarget(songs: List<Song>, saved: SavedPlaybackState): ResumeTarget? {
        if (songs.isEmpty()) return null
        val matchedIdx = saved.songId?.let { id -> songs.indexOfFirst { it.id == id } } ?: -1
        return if (matchedIdx >= 0) {
            ResumeTarget(
                index = matchedIdx,
                positionMs = clampRestorePosition(saved.positionMs, songs[matchedIdx].dur),
                matchedSavedSong = true
            )
        } else {
            ResumeTarget(
                index = 0,
                positionMs = 0L,
                matchedSavedSong = false
            )
        }
    }
}
