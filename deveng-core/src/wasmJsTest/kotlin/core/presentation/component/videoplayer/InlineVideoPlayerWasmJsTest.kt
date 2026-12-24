@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalTestApi::class)

package core.presentation.component.videoplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.browser.document
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event

class InlineVideoPlayerWasmJsTest {

    @Test
    fun inlineVideoPlayer_byDefault_isMutedLoopsAndSitsBehindTheCanvas() = runComposeUiTest {
        setContent { Player() }
        waitForIdle()

        val video = findVideo()

        assertTrue(video.muted)
        assertTrue(video.loop)
        assertEquals("-1", video.style.zIndex)
        assertSame(document.documentElement, video.parentNode)
        assertEquals(PLAYER_EDGE.toDouble(), video.getBoundingClientRect().width)
    }

    @Test
    fun inlineVideoPlayer_insideARoundClip_clearsOnlyTheClippedPart() = runComposeUiTest {
        setContent { Player(modifier = Modifier.clip(CircleShape)) }
        waitForIdle()

        val pixels = onRoot().captureToImage().toPixelMap()

        assertEquals(0f, pixels[pixels.width / 2, pixels.height / 2].alpha)
        assertEquals(Color.Red, pixels[0, 0])
    }

    @Test
    fun inlineVideoPlayer_unmuted_turnsTheSoundOnWithoutANewElement() = runComposeUiTest {
        var isMuted by mutableStateOf(true)
        setContent { Player(isMuted = isMuted) }
        waitForIdle()
        val video = findVideo()

        isMuted = false
        waitForIdle()

        assertFalse(video.muted)
        assertSame(video, findVideo())
    }

    @Test
    fun inlineVideoPlayer_firstPictureLoaded_isReported() = runComposeUiTest {
        var shownCount = 0
        setContent { Player(onFirstFrameShown = { shownCount++ }) }
        waitForIdle()

        findVideo().dispatchEvent(Event("loadeddata"))

        assertEquals(1, shownCount)
    }

    @Test
    fun inlineVideoPlayer_unplayableVideo_isReported() = runComposeUiTest {
        var failureCount = 0
        setContent { Player(onPlaybackFailed = { failureCount++ }) }
        waitForIdle()

        findVideo().dispatchEvent(Event("error"))

        assertTrue(failureCount >= 1)
    }

    @Test
    fun inlineVideoPlayer_leavingTheScreen_removesItsElement() = runComposeUiTest {
        var isShown by mutableStateOf(true)
        setContent { if (isShown) Player() }
        waitForIdle()

        isShown = false
        waitForIdle()

        assertNull(findVideoOrNull())
    }

    @androidx.compose.runtime.Composable
    private fun Player(
        modifier: Modifier = Modifier,
        isMuted: Boolean = true,
        onFirstFrameShown: () -> Unit = {},
        onPlaybackFailed: (Throwable) -> Unit = {},
    ) {
        Box(modifier = Modifier.size(PLAYER_EDGE.dp).background(Color.Red)) {
            InlineVideoPlayer(
                videoUrl = VIDEO_URL,
                videoContentDescription = "video",
                modifier = modifier.size(PLAYER_EDGE.dp),
                isMuted = isMuted,
                onFirstFrameShown = onFirstFrameShown,
                onPlaybackFailed = onPlaybackFailed,
            )
        }
    }

    private fun findVideo(): HTMLVideoElement = checkNotNull(findVideoOrNull())

    private fun findVideoOrNull(): HTMLVideoElement? =
        document.querySelector("video[src='$VIDEO_URL']") as HTMLVideoElement?

    private companion object {
        const val PLAYER_EDGE = 100
        const val VIDEO_URL = "data:video/mp4;base64,AAAA"
    }
}
