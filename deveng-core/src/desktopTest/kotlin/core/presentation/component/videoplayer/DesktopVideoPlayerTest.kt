package core.presentation.component.videoplayer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import core.presentation.component.videoplayer.fake.FakeVideoPlayerState
import core.presentation.component.videoplayer.fake.FakeVideoPlayerState.Companion.PAUSE
import core.presentation.component.videoplayer.fake.FakeVideoPlayerState.Companion.PLAY
import io.github.kdroidfilter.composemediaplayer.VideoPlayerError
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DesktopVideoPlayerTest {

    @Test
    fun openVideo_isSilentForThePlayerThreads() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        setContent { rememberDesktopVideoPlayerState(mediaKey = 1, videoUrl = VIDEO_URL, createPlayerState = { playerState }) }
        waitForIdle()

        assertEquals(0f, playerState.volumeSeenByPlayerThreadOnOpen)
    }

    @Test
    fun leaveComposition_disposesThePlayer() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var isShown by mutableStateOf(true)
        setContent {
            if (isShown) {
                rememberDesktopVideoPlayerState(mediaKey = 1, videoUrl = VIDEO_URL, createPlayerState = { playerState })
            }
        }
        waitForIdle()

        isShown = false
        waitForIdle()

        assertTrue(playerState.isDisposed)
    }

    @Test
    fun pauseVideo_whileLoading_pausesAfterTheFirstPicture() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var isPlaying by mutableStateOf(true)
        setContent { Player(playerState = playerState, isPlaying = isPlaying) }
        waitForIdle()

        isPlaying = false
        waitForIdle()
        playerState.showFirstFrame()
        waitForIdle()

        assertEquals(listOf(PAUSE), playerState.calls)
    }

    @Test
    fun startPaused_loadsSilentlyAndWaitsAtTheStart() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var isPlaying by mutableStateOf(false)
        setContent { Player(playerState = playerState, isPlaying = isPlaying, isMuted = false) }

        playerState.showFirstFrame()
        waitForIdle()
        assertEquals(listOf(PAUSE), playerState.calls)
        assertEquals(listOf(0f), playerState.seekedPositions)
        assertEquals(0f, playerState.volume)

        isPlaying = true
        waitForIdle()
        assertEquals(1f, playerState.volume)
    }

    @Test
    fun pauseVideo_whileAnEarlierPlayStillWaits_pausesOnceItPlays() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        setContent { Player(playerState = playerState, isPlaying = false) }
        playerState.showFirstFrame()
        waitForIdle()
        playerState.calls.clear()

        playerState.isPlaying = true
        waitForIdle()

        assertEquals(listOf(PAUSE), playerState.calls)
    }

    @Test
    fun showFirstFrame_whenOnlyThePositionIsObservable_isReported() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var shownCount = 0
        setContent { Player(playerState = playerState, onFirstFrameShown = { shownCount++ }) }
        playerState.hasMedia = true
        playerState.isLoading = false
        waitForIdle()

        playerState.sliderPos = 1f
        waitForIdle()

        assertEquals(1, shownCount)
    }

    @Test
    fun playVideo_afterAPausedStart_startsPlayback() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var isPlaying by mutableStateOf(false)
        setContent { Player(playerState = playerState, isPlaying = isPlaying) }
        playerState.showFirstFrame()
        waitForIdle()

        isPlaying = true
        waitForIdle()

        assertEquals(listOf(PAUSE, PLAY), playerState.calls)
    }

    @Test
    fun composePlayingVideo_thatCannotBeLoaded_isNotPlayedAgain() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        setContent { Player(playerState = playerState) }

        playerState.error = VideoPlayerError.SourceError(message = FAILURE_MESSAGE)
        waitForIdle()

        assertTrue(playerState.calls.isEmpty())
    }

    @Test
    fun reachEnd_withoutLooping_staysAtTheEnd() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        setContent { Player(playerState = playerState, isLooping = false) }
        playerState.showFirstFrame()
        waitForIdle()
        playerState.calls.clear()

        playerState.reachEnd()
        waitForIdle()

        assertTrue(playerState.calls.isEmpty())
    }

    @Test
    fun changeSoundAndLooping_whilePlaying_reachesThePlayer() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var isMuted by mutableStateOf(true)
        var isLooping by mutableStateOf(true)
        setContent { Player(playerState = playerState, isMuted = isMuted, isLooping = isLooping) }
        waitForIdle()
        assertEquals(0f, playerState.volume)
        assertTrue(playerState.loop)

        isMuted = false
        isLooping = false
        waitForIdle()

        assertEquals(1f, playerState.volume)
        assertFalse(playerState.loop)
    }

    @Test
    fun stopLoading_withoutAPicture_reportsNoFirstPicture() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var shownCount = 0
        setContent { Player(playerState = playerState, onFirstFrameShown = { shownCount++ }) }

        playerState.hasMedia = true
        playerState.isLoading = false
        waitForIdle()

        assertEquals(0, shownCount)
    }

    @Test
    fun showFirstPicture_isReportedOnce() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        var shownCount = 0
        setContent { Player(playerState = playerState, onFirstFrameShown = { shownCount++ }) }
        waitForIdle()
        assertEquals(0, shownCount)

        playerState.showFirstFrame()
        waitForIdle()
        playerState.isLoading = true
        waitForIdle()
        playerState.isLoading = false
        waitForIdle()

        assertEquals(1, shownCount)
    }

    @Test
    fun failToLoad_reportsTheReasonAndNoFirstPicture() = runComposeUiTest {
        val playerState = FakeVideoPlayerState()
        val failures = mutableListOf<Throwable>()
        var shownCount = 0
        setContent {
            Player(playerState = playerState, onFirstFrameShown = { shownCount++ }, onPlaybackFailed = { failures += it })
        }

        playerState.isLoading = false
        playerState.error = VideoPlayerError.SourceError(message = FAILURE_MESSAGE)
        waitForIdle()

        assertContains(failures.single().message.orEmpty(), FAILURE_MESSAGE)
        assertEquals(0, shownCount)
    }

    @Composable
    private fun Player(
        playerState: FakeVideoPlayerState,
        isPlaying: Boolean = true,
        isMuted: Boolean = true,
        isLooping: Boolean = true,
        onFirstFrameShown: () -> Unit = {},
        onPlaybackFailed: (Throwable) -> Unit = {},
    ) = DesktopVideoPlayerEffects(
        playerState = playerState,
        isPlaying = isPlaying,
        isMuted = isMuted,
        isLooping = isLooping,
        onFirstFrameShown = onFirstFrameShown,
        onPlaybackFailed = onPlaybackFailed,
    )

    private companion object {
        const val VIDEO_URL = "video.mp4"
        const val FAILURE_MESSAGE = "no such file"
    }
}
