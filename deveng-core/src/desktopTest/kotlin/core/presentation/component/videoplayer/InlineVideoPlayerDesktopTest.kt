package core.presentation.component.videoplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import core.testing.TestVideo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Plays a real file, see [TestVideo]. */
@OptIn(ExperimentalTestApi::class)
class InlineVideoPlayerDesktopTest {
    private val video = TestVideo()

    @BeforeTest
    fun setUp() = video.create()

    @AfterTest
    fun tearDown() = video.delete()

    @Test
    fun playVideo_wideVideoInASquare_showsItsMiddleInItsOwnShape() = runComposeUiTest {
        var isFirstFrameShown = false
        setContent {
            Box(Modifier.background(Color.Green)) {
                InlineVideoPlayer(
                    videoUrl = video.path,
                    videoContentDescription = DESCRIPTION,
                    modifier = Modifier.size(PLAYER_EDGE.dp),
                    onFirstFrameShown = { isFirstFrameShown = true },
                )
            }
        }

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { isFirstFrameShown }
        lateinit var pixels: PixelMap
        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) {
            pixels = capturePlayer()
            pixels.isRedAt(x = 0, y = 0)
        }

        assertTrue(pixels.isRedAt(x = pixels.width / 2 - EDGE_MARGIN, y = pixels.height - 1))
        assertTrue(pixels.isBlueAt(x = pixels.width / 2 + EDGE_MARGIN, y = 0))
        assertTrue(pixels.isBlueAt(x = pixels.width - 1, y = pixels.height - 1))
    }

    @Test
    fun startPaused_showsTheFirstPicture() = runComposeUiTest {
        setContent {
            InlineVideoPlayer(
                videoUrl = video.path,
                videoContentDescription = DESCRIPTION,
                modifier = Modifier.size(PLAYER_EDGE.dp),
                isPlaying = false,
            )
        }

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { capturePlayer().isRedAt(x = 0, y = 0) }
    }

    @Test
    fun playMissingFile_reportsTheFailure() = runComposeUiTest {
        val failures = mutableListOf<Throwable>()
        setContent {
            InlineVideoPlayer(
                videoUrl = video.path + ".missing",
                videoContentDescription = DESCRIPTION,
                modifier = Modifier.size(PLAYER_EDGE.dp),
                onPlaybackFailed = { failures += it },
            )
        }

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { failures.isNotEmpty() }

        assertEquals(1, failures.size)
    }

    @Test
    fun changeVideo_playsTheNewOne() = runComposeUiTest {
        var videoUrl by mutableStateOf(video.path + ".missing")
        setContent {
            InlineVideoPlayer(
                videoUrl = videoUrl,
                videoContentDescription = DESCRIPTION,
                modifier = Modifier.size(PLAYER_EDGE.dp),
            )
        }
        waitForIdle()

        videoUrl = video.path

        waitUntil(timeoutMillis = LOAD_TIMEOUT_MILLIS) { capturePlayer().isRedAt(x = 0, y = 0) }
    }

    private fun ComposeUiTest.capturePlayer(): PixelMap =
        onNodeWithContentDescription(DESCRIPTION).captureToImage().toPixelMap()

    private fun PixelMap.isRedAt(x: Int, y: Int): Boolean = TestVideo.isRed(this[x, y])

    private fun PixelMap.isBlueAt(x: Int, y: Int): Boolean = TestVideo.isBlue(this[x, y])

    private companion object {
        const val DESCRIPTION = "Video"
        const val PLAYER_EDGE = 90
        const val EDGE_MARGIN = 12
        const val LOAD_TIMEOUT_MILLIS = 15_000L
    }
}
