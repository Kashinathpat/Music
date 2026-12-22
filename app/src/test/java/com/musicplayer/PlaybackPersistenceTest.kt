package com.musicplayer

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PlaybackPersistenceTest {
    private lateinit var context: Context

    private fun sampleSongs() = listOf(
        Song("10", "First", "Artist A", "Album A", 120, MusicDatabase.DEFAULT_PALETTE),
        Song("20", "Second", "Artist B", "Album B", 240, MusicDatabase.DEFAULT_PALETTE),
        Song("30", "Third", "Artist C", "Album C", 1, MusicDatabase.DEFAULT_PALETTE)
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PlaybackStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun playbackStore_defaultsAndRoundTrip() {
        val empty = PlaybackStore.load(context)
        assertNull(empty.songId)
        assertEquals(0L, empty.positionMs)
        assertFalse(empty.shuffle)
        assertEquals(RepeatMode.OFF, empty.repeatMode)

        PlaybackStore.saveSnapshot(
            context = context,
            songId = "20",
            positionMs = 83_450L,
            shuffle = true,
            repeatMode = RepeatMode.ONE
        )
        val restored = PlaybackStore.load(context)
        assertEquals("20", restored.songId)
        assertEquals(83_450L, restored.positionMs)
        assertTrue(restored.shuffle)
        assertEquals(RepeatMode.ONE, restored.repeatMode)

        // Negative position clamps to 0; blank songId does not overwrite saved song
        PlaybackStore.saveTrackAndPosition(context, "   ", 5000L)
        PlaybackStore.saveSnapshot(context, "20", -500L, false, RepeatMode.ALL)
        val clamped = PlaybackStore.load(context)
        assertEquals("20", clamped.songId)
        assertEquals(0L, clamped.positionMs)
        assertFalse(clamped.shuffle)
        assertEquals(RepeatMode.ALL, clamped.repeatMode)
    }

    @Test
    fun resolveResumeTarget_matchesClampsAndFallsBack() {
        val songs = sampleSongs()

        val matched = PlaybackStore.resolveResumeTarget(
            songs,
            SavedPlaybackState(songId = "20", positionMs = 95_000L, shuffle = true, repeatMode = RepeatMode.ALL)
        )!!
        assertEquals(1, matched.index)
        assertEquals(95_000L, matched.positionMs)
        assertTrue(matched.matchedSavedSong)

        val clampedPastDuration = PlaybackStore.resolveResumeTarget(
            songs,
            SavedPlaybackState(songId = "10", positionMs = 999_000L)
        )!!
        assertEquals(0, clampedPastDuration.index)
        assertEquals(120_000L, clampedPastDuration.positionMs)
        assertTrue(clampedPastDuration.matchedSavedSong)

        // Unknown MediaStore duration (dur = 1s) preserves saved position so ExoPlayer can clamp later
        val unknownDur = PlaybackStore.resolveResumeTarget(
            songs,
            SavedPlaybackState(songId = "30", positionMs = 42_000L)
        )!!
        assertEquals(2, unknownDur.index)
        assertEquals(42_000L, unknownDur.positionMs)

        // Deleted/missing song falls back to first track paused at 0:00
        val missing = PlaybackStore.resolveResumeTarget(
            songs,
            SavedPlaybackState(songId = "deleted-id", positionMs = 55_000L)
        )!!
        assertEquals(0, missing.index)
        assertEquals(0L, missing.positionMs)
        assertFalse(missing.matchedSavedSong)

        assertNull(PlaybackStore.resolveResumeTarget(emptyList(), SavedPlaybackState(songId = "20", positionMs = 10_000L)))
    }

    @Test
    fun viewModel_restoresPreferencesAndResumeState_andPersistsToggles() {
        PlaybackStore.saveSnapshot(
            context = context,
            songId = "20",
            positionMs = 64_200L,
            shuffle = true,
            repeatMode = RepeatMode.ALL
        )
        val vm = MusicViewModel()
        vm.loadPreferences(context)
        assertTrue(vm.shuffle)
        assertEquals(RepeatMode.ALL, vm.repeat)

        vm.songs = sampleSongs()
        vm.applyRestoredState(PlaybackStore.load(context))
        assertEquals(1, vm.currentIdx)
        assertEquals(64_200L, vm.anchorPositionMs)
        assertEquals(64.2f, vm.progress, 0.01f)
        assertTrue(vm.started)

        // Toggles persist even before a MediaController finishes connecting
        vm.toggleShuffle()
        vm.cycleRepeat()
        val afterToggles = PlaybackStore.load(context)
        assertFalse(afterToggles.shuffle)
        assertEquals(RepeatMode.ONE, afterToggles.repeatMode)
    }

    @Test
    fun viewModel_externalIntentOverridesSavedResumeState() {
        PlaybackStore.saveSnapshot(context, songId = "20", positionMs = 90_000L, shuffle = false, repeatMode = RepeatMode.OFF)
        val vm = MusicViewModel()
        vm.loadPreferences(context)
        vm.songs = sampleSongs()
        // Simulate an incoming VIEW intent queued before library load finishes
        vm.playSong("10", open = true)
        vm.applyRestoredState(PlaybackStore.load(context))
        assertEquals(0, vm.currentIdx)
        assertEquals(0L, vm.anchorPositionMs)
    }

    @Test
    fun manifest_registersMediaButtonReceiverAndServiceFilter() {
        val pm = context.packageManager

        val receivers = pm.queryBroadcastReceivers(Intent(Intent.ACTION_MEDIA_BUTTON), 0)
        assertTrue(
            "Expected androidx.media3.session.MediaButtonReceiver to handle ACTION_MEDIA_BUTTON",
            receivers.any {
                it.activityInfo.packageName == context.packageName &&
                    it.activityInfo.name == "androidx.media3.session.MediaButtonReceiver" &&
                    it.activityInfo.exported
            }
        )

        val services = pm.queryIntentServices(Intent(Intent.ACTION_MEDIA_BUTTON), 0)
        assertTrue(
            "Expected PlaybackService to declare ACTION_MEDIA_BUTTON",
            services.any {
                it.serviceInfo.packageName == context.packageName &&
                    it.serviceInfo.name == PlaybackService::class.java.name &&
                    it.serviceInfo.exported
            }
        )
    }
}
