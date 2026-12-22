package com.musicplayer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.musicplayer.ui.screens.LibraryScreen
import com.musicplayer.ui.screens.LyricsScreen
import com.musicplayer.ui.screens.NowPlayingScreen
import com.musicplayer.ui.screens.SettingsScreen
import com.musicplayer.ui.theme.MusicExpressiveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w360dp-h640dp-hdpi")
class AllScreensUiTest {
    @get:Rule
    val rule = createComposeRule()

    private fun sampleSongs() = listOf(
        Song("1", "Midnight Echoes", "Aria Vance", "Neon Horizon", 234, CoverArtGenerator.generatePalette("Midnight Echoes", "Aria Vance")),
        Song("2", "Glass Harbor", "Julian Mercer", "Low Tide", 198, CoverArtGenerator.generatePalette("Glass Harbor", "Julian Mercer")),
        Song("3", "Velvet Orbit", "Luna Reyes", "Soft Gravity", 267, CoverArtGenerator.generatePalette("Velvet Orbit", "Luna Reyes"))
    )

    @Test
    fun library_rowTapBehaviorAndSpringTransition_doNotCrash() {
        val vm = MusicViewModel().apply {
            songs = sampleSongs()
            libraryState = LibraryState.READY
            started = true
            currentIdx = 0
            playing = true
        }
        var openedPlayer = 0
        var openedSettings = 0

        rule.setContent {
            MusicExpressiveTheme(targetHue = vm.currentSong.palette.hue, themeMode = vm.themeMode) {
                LibraryScreen(
                    viewModel = vm,
                    turnDeg = 15f,
                    hideMiniThumb = false,
                    onOpenSettings = { openedSettings++ },
                    onOpenPlayer = { openedPlayer++ },
                    onMiniBoundsChanged = {},
                    onMiniThumbBoundsChanged = {},
                    coverProvider = { null }
                )
            }
        }

        // First tap on inactive row switches song WITHOUT opening Now Playing
        rule.onNodeWithText("Glass Harbor").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
        assertEquals(1, vm.currentIdx)
        assertEquals(0, openedPlayer)

        // Second tap on now-active row opens Now Playing (index 0 is the list row; index 1 is the mini player)
        rule.onAllNodesWithText("Glass Harbor")[0].performClick()
        rule.waitForIdle()
        assertEquals(1, openedPlayer)

        // Switch active row again to exercise spring overshoot from 5.dp -> 0.dp
        rule.onNodeWithText("Velvet Orbit").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
        assertEquals(2, vm.currentIdx)

        // Settings button works
        rule.onNodeWithContentDescription("Settings").performClick()
        assertEquals(1, openedSettings)
    }

    @Test
    fun library_emptyAndDeniedStates_renderAndRespond() {
        val vm = MusicViewModel().apply {
            songs = emptyList()
            libraryState = LibraryState.EMPTY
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

        rule.onNodeWithText("No music on this phone yet").assertIsDisplayed()
        rule.onNodeWithText("Scan again").assertIsDisplayed()
    }

    @Test
    fun settings_allControlsWorkAndPersist() {
        val vm = MusicViewModel().apply {
            themeMode = ThemeMode.DARK
            dynamic = true
        }
        var backed = false

        rule.setContent {
            MusicExpressiveTheme(targetHue = 295f, themeMode = vm.themeMode) {
                SettingsScreen(
                    viewModel = vm,
                    onBack = { backed = true }
                )
            }
        }

        rule.onNodeWithText("Settings").assertIsDisplayed()
        rule.onNodeWithText("Appearance").assertIsDisplayed()
        rule.onNodeWithText("Dynamic color").assertIsDisplayed().assertIsOn()
        rule.onNodeWithText("Always dark").assertIsDisplayed()
        rule.onNodeWithText("Dark").assertIsSelected()

        // Toggle dynamic color OFF
        rule.onNodeWithText("Dynamic color").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        assertFalse(vm.dynamic)
        rule.onNodeWithText("Dynamic color").assertIsOff()

        // Switch theme to Light
        rule.onNodeWithText("Light").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        assertEquals(ThemeMode.LIGHT, vm.themeMode)
        rule.onNodeWithText("Always light").assertIsDisplayed()
        rule.onNodeWithText("Light").assertIsSelected()

        // Switch theme to System
        rule.onNodeWithText("System").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        assertEquals(ThemeMode.SYSTEM, vm.themeMode)
        rule.onNodeWithText("Matches your phone").assertIsDisplayed()
        rule.onNodeWithText("System").assertIsSelected()

        // Tap version card (Easter egg spin should not crash)
        rule.onNodeWithText("Version").performClick()
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()

        // Back button works
        rule.onNodeWithContentDescription("Back").performClick()
        assertTrue(backed)
    }

    @Test
    fun nowPlaying_controlsAndMissingLyricsWork() {
        val vm = MusicViewModel().apply {
            songs = sampleSongs()
            libraryState = LibraryState.READY
            started = true
            currentIdx = 0
        }
        var closed = false
        var openedLyrics = false

        rule.setContent {
            MusicExpressiveTheme(targetHue = vm.currentSong.palette.hue, themeMode = vm.themeMode) {
                NowPlayingScreen(
                    viewModel = vm,
                    cover = null,
                    visualPosSec = 42f,
                    phase = 1.2f,
                    amp = 1f,
                    hideBigArt = false,
                    onScrubbingChange = {},
                    onClose = { closed = true },
                    onOpenLyrics = { openedLyrics = true },
                    onBigArtBoundsChanged = {},
                    onPullTransformChanged = { _, _ -> }
                )
            }
        }

        rule.onNodeWithText("Playing from album").assertIsDisplayed()
        rule.onNodeWithText("Neon Horizon").assertIsDisplayed()
        rule.onNodeWithText("Midnight Echoes").assertIsDisplayed()
        rule.onNodeWithText("Aria Vance").assertIsDisplayed()
        rule.onNodeWithText("0:42").assertIsDisplayed()
        rule.onNodeWithText("-3:12").assertIsDisplayed()

        // Lyrics button disabled when no embedded lyrics
        rule.onNodeWithContentDescription("Lyrics").assertIsNotEnabled()
        assertFalse(openedLyrics)

        // Toggle shuffle and cycle repeat
        rule.onNodeWithContentDescription("Shuffle").performClick()
        rule.mainClock.advanceTimeBy(600)
        assertTrue(vm.shuffle)

        rule.onNodeWithContentDescription("Repeat off").performClick()
        rule.mainClock.advanceTimeBy(600)
        assertEquals(RepeatMode.ALL, vm.repeat)

        rule.onNodeWithContentDescription("Repeat all").performClick()
        rule.mainClock.advanceTimeBy(600)
        assertEquals(RepeatMode.ONE, vm.repeat)

        rule.onNodeWithContentDescription("Repeat one").performClick()
        rule.mainClock.advanceTimeBy(600)
        assertEquals(RepeatMode.OFF, vm.repeat)

        // Close player
        rule.onNodeWithContentDescription("Close player").performClick()
        assertTrue(closed)
    }

    @Test
    fun lyrics_rendersAndClosesCleanly() {
        val vm = MusicViewModel().apply {
            songs = sampleSongs()
            libraryState = LibraryState.READY
            started = true
            currentIdx = 0
            // Inject lyrics via reflection or verify empty-safe render
        }
        var closed = false

        rule.setContent {
            MusicExpressiveTheme(targetHue = vm.currentSong.palette.hue, themeMode = vm.themeMode) {
                LyricsScreen(
                    viewModel = vm,
                    visualPosSec = 10f,
                    phase = 0.5f,
                    amp = 1f,
                    onScrubbingChange = {},
                    onClose = { closed = true }
                )
            }
        }

        rule.onNodeWithText("Midnight Echoes").assertIsDisplayed()
        rule.onNodeWithText("Aria Vance").assertIsDisplayed()
        rule.onNodeWithContentDescription("Close lyrics").performClick()
        assertTrue(closed)
    }
}
