package com.musicplayer

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import com.musicplayer.ui.components.SongInfoSheet
import com.musicplayer.ui.screens.LibraryScreen
import com.musicplayer.ui.screens.SettingsScreen
import com.musicplayer.ui.theme.MusicExpressiveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w360dp-h640dp-hdpi")
class LibraryFeaturesTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var context: Context

    private fun sampleSongs() = listOf(
        Song("1", "Voice Note", "Me", "", 12, MusicDatabase.DEFAULT_PALETTE, folder = "WhatsApp/Media/WhatsApp Audio"),
        Song("2", "Full Track", "Artist A", "Album A", 210, MusicDatabase.DEFAULT_PALETTE, folder = "Music/Favorites"),
        Song("3", "Outro Clip", "Artist B", "Album B", 45, MusicDatabase.DEFAULT_PALETTE, folder = "Music/Clips")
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
    fun folderNormalizationAndFormatHelpers() {
        assertEquals("Music/Rock", AudioLibrary.normalizeFolder("/storage/emulated/0/Music/Rock/song.mp3", null))
        assertEquals("Music/Rock", AudioLibrary.normalizeFolder(null, "Music/Rock/"))
        assertEquals("Rock", AudioLibrary.folderDisplayName("Music/Rock"))
        assertEquals("Internal storage", AudioLibrary.folderDisplayName(""))

        assertEquals("MP3", AudioLibrary.formatLabel("audio/mpeg", "/Music/a.mp3"))
        assertEquals("FLAC", AudioLibrary.formatLabel("audio/flac", "/Music/a.flac"))
        assertEquals("M4A", AudioLibrary.formatLabel("audio/mp4", "/Music/a.m4a"))
        assertEquals("OPUS", AudioLibrary.formatLabel("audio/ogg", "/Music/note.opus"))
        assertEquals("320 KB", AudioLibrary.formatFileSize(320 * 1024L))
        assertEquals("4.5 MB", AudioLibrary.formatFileSize((4.5 * 1024 * 1024).toLong()))
        assertEquals("48 kHz", AudioLibrary.formatSampleRate(48000))
        assertEquals("44.1 kHz", AudioLibrary.formatSampleRate(44100))

        // Bogus VBR first-frame 32 kbps header falls back to average file bitrate
        val vbr = AudioLibrary.resolveBitrateKbps(32, (8.1 * 1024 * 1024).toLong(), 247)
        assertTrue(vbr.second)
        assertTrue((vbr.first ?: 0) in 250..290)

        // Normal CBR 320 kbps is kept exact
        assertEquals(320 to false, AudioLibrary.resolveBitrateKbps(320, (8.1 * 1024 * 1024).toLong(), 247))

        // Missing reported bitrate estimates from size/duration
        val missing = AudioLibrary.resolveBitrateKbps(null, 4_000_000L, 200)
        assertEquals(160 to true, missing)
    }

    @Test
    fun filterPrefsRoundTripAndApplyFilter() {
        val defaults = PlaybackStore.loadFilter(context)
        assertEquals(0, defaults.minDurationSec)
        assertTrue(defaults.excludedFolders.isEmpty())

        PlaybackStore.saveMinDurationSec(context, 30)
        PlaybackStore.saveExcludedFolders(context, setOf("Music/Clips"))
        val saved = PlaybackStore.loadFilter(context)
        assertEquals(30, saved.minDurationSec)
        assertEquals(setOf("Music/Clips"), saved.excludedFolders)

        val filtered = AudioLibrary.applyFilter(sampleSongs(), saved)
        assertEquals(listOf("2"), filtered.map { it.id })
    }

    @Test
    fun library_filteredEmptyStateShowsHelpfulMessage() {
        val vm = MusicViewModel().apply {
            applyFilterForTest(LibraryFilter(minDurationSec = 60, excludedFolders = setOf("Music/Favorites")), sampleSongs())
        }
        rule.setContent {
            MusicExpressiveTheme(targetHue = 295f, themeMode = ThemeMode.DARK) {
                LibraryScreen(
                    viewModel = vm,
                    turnDeg = 0f,
                    hideMiniThumb = false,
                    onOpenSettings = {},
                    onOpenPlayer = {},
                    onMiniBoundsChanged = {},
                    onMiniThumbBoundsChanged = {},
                    coverProvider = { null }
                )
            }
        }
        rule.onNodeWithText("All audio is hidden").assertIsDisplayed()
        assertEquals(3, vm.totalAudioCount)
        assertEquals(3, vm.availableFolders.size)
    }

    @Test
    fun settings_libraryFiltersWorkAndExpandFolders() {
        val vm = MusicViewModel().apply {
            applyFilterForTest(LibraryFilter(), sampleSongs())
        }
        rule.setContent {
            MusicExpressiveTheme(targetHue = 295f, themeMode = ThemeMode.DARK) {
                SettingsScreen(viewModel = vm, onBack = {})
            }
        }

        rule.onNodeWithText("Library").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("30s").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        assertEquals(30, vm.minDurationSec)
        assertEquals(30, PlaybackStore.loadFilter(context).minDurationSec)
        rule.onNodeWithText("30s").assertIsSelected()
        rule.onNodeWithText("Hide clips under 30 sec").assertIsDisplayed()

        rule.onNodeWithText("Excluded folders").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.onNodeWithText("WhatsApp Audio").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("WhatsApp Audio").performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        assertTrue("WhatsApp/Media/WhatsApp Audio" in vm.excludedFolders)
        assertTrue("WhatsApp/Media/WhatsApp Audio" in PlaybackStore.loadFilter(context).excludedFolders)
        rule.onNodeWithText("1 folder hidden").assertIsDisplayed()
    }

    @Test
    fun songInfoSheet_displaysPathFormatBitrateAndShare() {
        val song = sampleSongs()[1]
        val info = SongInfo(
            filePath = "/storage/emulated/0/Music/Favorites/Full Track.mp3",
            format = "MP3",
            bitrateKbps = 320,
            sampleRateHz = 44100,
            fileSizeBytes = (8.2 * 1024 * 1024).toLong(),
            mimeType = "audio/mpeg"
        )
        var dismissed = false
        rule.setContent {
            MusicExpressiveTheme(targetHue = 295f, themeMode = ThemeMode.DARK) {
                SongInfoSheet(
                    song = song,
                    cover = null,
                    preloadedInfo = info,
                    onDismiss = { dismissed = true }
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("/storage/emulated/0/Music/Favorites/Full Track.mp3").assertIsDisplayed()
        rule.onNodeWithText("MP3 · 44.1 kHz · 8.2 MB").assertIsDisplayed()
        rule.onNodeWithText("320 kbps").assertIsDisplayed()
        rule.onNodeWithText("Share audio").assertIsDisplayed()
        assertFalse(dismissed)
    }

    @Test
    fun libraryRow_hasMoreOptionsButton() {
        val vm = MusicViewModel().apply {
            applyFilterForTest(LibraryFilter(), sampleSongs())
        }
        rule.setContent {
            MusicExpressiveTheme(targetHue = 295f, themeMode = ThemeMode.DARK) {
                LibraryScreen(
                    viewModel = vm,
                    turnDeg = 0f,
                    hideMiniThumb = false,
                    onOpenSettings = {},
                    onOpenPlayer = {},
                    onMiniBoundsChanged = {},
                    onMiniThumbBoundsChanged = {},
                    coverProvider = { null }
                )
            }
        }
        rule.onNodeWithContentDescription("Song info for Full Track").assertIsDisplayed().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("File path").assertIsDisplayed()
        rule.onNodeWithText("Format").assertIsDisplayed()
        rule.onNodeWithText("Bitrate").assertIsDisplayed()
        rule.onNodeWithText("Share audio").assertIsDisplayed()
    }
}
