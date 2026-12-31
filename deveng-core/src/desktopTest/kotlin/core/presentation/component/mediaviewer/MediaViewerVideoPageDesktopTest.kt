package core.presentation.component.mediaviewer

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import core.presentation.component.videoplayer.DesktopVideoPlayerEffects
import core.presentation.component.videoplayer.rememberDesktopVideoPlayerState
import core.testing.TestVideo
import io.github.kdroidfilter.composemediaplayer.VideoPlayerState
import io.github.kdroidfilter.composemediaplayer.VideoPlayerSurface
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Plays a real file, see [TestVideo]. */
@OptIn(ExperimentalTestApi::class)
class MediaViewerVideoPageDesktopTest {
    private val video = TestVideo()

    @BeforeTest
    fun setUp() = video.create()

    @AfterTest
    fun tearDown() = video.delete()

    @Test
    fun composeInactivePage_showsTheFirstPicture() = runComposeUiTest {
        setContent {
            MediaViewerVideoPage(
                mediaId = 1,
                videoUrl = video.path,
                videoContentDescription = DESCRIPTION,
                modifier = Modifier.size(width = PAGE_WIDTH.dp, height = PAGE_HEIGHT.dp),
                arePlayerControlsVisible = false,
                isActive = false,
            )
        }

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { isLeftHalfRed() }
    }

    @Test
    fun seekVideo_whilePaused_showsThePictureOfThatPlace() = runComposeUiTest {
        lateinit var playerState: VideoPlayerState
        lateinit var playbackControls: DesktopVideoPlaybackControls
        setContent {
            playerState = rememberDesktopVideoPlayerState(mediaKey = 1, videoUrl = video.path)
            playbackControls = remember(playerState) { DesktopVideoPlaybackControls(playerState = playerState) }
            DesktopVideoPlayerEffects(
                playerState = playerState,
                isPlaying = false,
                isMuted = true,
                isLooping = true,
                onFirstFrameShown = playbackControls::startReporting,
                onPlaybackFailed = { error -> throw error },
            )
            VideoPlayerSurface(
                playerState = playerState,
                modifier = Modifier
                    .size(width = PAGE_WIDTH.dp, height = PAGE_HEIGHT.dp)
                    .semantics { contentDescription = DESCRIPTION },
            )
        }
        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { isLeftHalfRed() && !playerState.isPlaying }
        // The clock of a Compose test runs ahead of the decoder, so the repeated seeks need a real one.
        val realTimeScope = CoroutineScope(Dispatchers.Default)
        realTimeScope.launch { playbackControls.followPlayer() }

        playbackControls.seekToFraction(fraction = PLACE_WITH_SWAPPED_COLORS)

        try {
            waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { isLeftHalfBlue() }
        } finally {
            realTimeScope.cancel()
        }
    }

    @Test
    fun playVideo_untilItsEnd_goesBackToTheFirstPictureAndStops() = runComposeUiTest {
        var endCount = 0
        val progress = mutableListOf<Float>()
        setContent {
            MediaViewerVideoPage(
                mediaId = 1,
                videoUrl = video.path,
                videoContentDescription = DESCRIPTION,
                modifier = Modifier.size(width = PAGE_WIDTH.dp, height = PAGE_HEIGHT.dp),
                arePlayerControlsVisible = false,
                onPlaybackProgress = { progress += it },
                onPlaybackEnded = { endCount++ },
            )
        }

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { isLeftHalfBlue() }
        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { endCount == 1 && isLeftHalfRed() }

        assertEquals(1f, progress.last())
    }

    @Test
    fun loadVideo_showsAProgressIndicatorUntilTheFirstPicture() = runComposeUiTest {
        setContent { PageWithControls(videoUrl = video.path) }
        onNode(LOADING_INDICATOR).assertExists()

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { onAllNodes(LOADING_INDICATOR).fetchSemanticsNodes().isEmpty() }

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { isLeftHalfRed() }
    }

    @Test
    fun loadMissingVideo_hidesTheProgressIndicator() = runComposeUiTest {
        setContent { PageWithControls(videoUrl = video.path + ".missing") }

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { onAllNodes(LOADING_INDICATOR).fetchSemanticsNodes().isEmpty() }
    }

    @Composable
    private fun PageWithControls(videoUrl: String) = MediaViewerVideoPage(
        mediaId = 1,
        videoUrl = videoUrl,
        videoContentDescription = DESCRIPTION,
        modifier = Modifier.size(width = PAGE_WIDTH.dp, height = PAGE_HEIGHT.dp),
        isActive = false,
    )

    private fun ComposeUiTest.leftHalfColor() = onNodeWithContentDescription(DESCRIPTION).captureToImage().toPixelMap()
        .let { pixels -> pixels[pixels.width / 4, pixels.height / 2] }

    private fun ComposeUiTest.isLeftHalfRed(): Boolean = TestVideo.isRed(leftHalfColor())

    private fun ComposeUiTest.isLeftHalfBlue(): Boolean = TestVideo.isBlue(leftHalfColor())

    private companion object {
        val LOADING_INDICATOR = hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)
        const val DESCRIPTION = "Video"
        const val PAGE_WIDTH = 320
        const val PAGE_HEIGHT = 180
        const val PLACE_WITH_SWAPPED_COLORS = 0.75f
        const val LOAD_TIMEOUT_MILLIS = 15_000L
    }
}
