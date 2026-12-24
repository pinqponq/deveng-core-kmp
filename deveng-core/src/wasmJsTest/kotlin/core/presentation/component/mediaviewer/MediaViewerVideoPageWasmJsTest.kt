@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalTestApi::class)

package core.presentation.component.mediaviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.browser.document
import org.w3c.dom.HTMLVideoElement

class MediaViewerVideoPageWasmJsTest {

    @BeforeTest
    fun setUp() {
        makeBodyShadowHostWithoutSlot()
    }

    @Test
    fun mediaViewerVideoPage_whenBodyIsShadowHost_mountsVideoOnDocumentElement() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = false) }
        waitForIdle()

        assertSame(document.documentElement, findVideo().parentNode)
    }

    @Test
    fun mediaViewerVideoPage_whenBodyIsShadowHost_rendersVideoWithPageSize() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = false) }
        waitForIdle()

        val bounds = findVideo().getBoundingClientRect()

        assertEquals(PAGE_SIZE_DP.toDouble(), bounds.width)
        assertEquals(PAGE_SIZE_DP.toDouble(), bounds.height)
    }

    @Test
    fun mediaViewerVideoPage_withControlsHidden_placesVideoBehindCanvasAndClearsPageArea() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = false) }
        waitForIdle()

        val video = findVideo()
        val pageCenterPixel = onRoot().captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2] }

        assertEquals(Z_INDEX_BEHIND_CANVAS, video.style.zIndex)
        assertEquals(POINTER_EVENTS_PASSED_THROUGH, video.style.getPropertyValue(POINTER_EVENTS_PROPERTY))
        assertEquals(0f, pageCenterPixel.alpha)
        assertTrue(isCanvasTransparencyStyleInstalled())
    }

    @Test
    fun mediaViewerVideoPage_withControlsVisible_keepsVideoBehindCanvasUnderComposeControls() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = true) }
        waitForIdle()

        val video = findVideo()
        val pageTopPixel = onRoot().captureToImage().toPixelMap().let { it[it.width / 2, 0] }

        assertEquals(Z_INDEX_BEHIND_CANVAS, video.style.zIndex)
        assertEquals(POINTER_EVENTS_PASSED_THROUGH, video.style.getPropertyValue(POINTER_EVENTS_PROPERTY))
        assertFalse(video.controls)
        assertEquals(0f, pageTopPixel.alpha)
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertExists()
    }

    @Test
    fun mediaViewerVideoPage_withControlsHidden_showsNoComposeControls() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = false) }
        waitForIdle()

        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertDoesNotExist()
    }

    @Test
    fun mediaViewerVideoPage_clickMuteButton_mutesVideo() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = true, pageSizeDp = WIDE_PAGE_SIZE_DP) }
        waitForIdle()

        // String resources are not served to this test run, so the button is found by its place.
        onAllNodes(hasClickAction()).onLast().performClick()
        waitForIdle()

        assertTrue(findVideo().muted)
    }

    @Test
    fun mediaViewerVideoPage_clickPlayButton_startsAndThenPausesVideo() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = true, pageSizeDp = WIDE_PAGE_SIZE_DP) }
        waitForIdle()
        val video = findVideo()
        replacePlayback(video)

        onAllNodes(hasClickAction())[PLAY_BUTTON_INDEX].performClick()
        assertFalse(video.paused)

        mainClock.advanceTimeBy(CLICK_DEBOUNCE_MILLIS)
        onAllNodes(hasClickAction())[PLAY_BUTTON_INDEX].performClick()
        assertTrue(video.paused)
    }

    @Test
    fun mediaViewerVideoPage_whenPlaybackIsPausedByCaller_offersPlay() = runComposeUiTest {
        var isPlaybackPaused by mutableStateOf(false)
        assertPlayOfferedAfter(
            page = {
                VideoPageOverRed(
                    areControlsVisible = true,
                    pageSizeDp = WIDE_PAGE_SIZE_DP,
                    isPlaybackPaused = isPlaybackPaused,
                )
            },
            pause = { isPlaybackPaused = true },
        )
    }

    @Test
    fun mediaViewerVideoPage_whenPageLosesFocus_offersPlay() = runComposeUiTest {
        var isActive by mutableStateOf(true)
        assertPlayOfferedAfter(
            page = { VideoPageOverRed(areControlsVisible = true, pageSizeDp = WIDE_PAGE_SIZE_DP, isActive = isActive) },
            pause = { isActive = false },
        )
    }

    @Test
    fun mediaViewerVideoPage_moveSeekBar_seeksVideo() = runComposeUiTest {
        setContent { VideoPageOverRed(areControlsVisible = true, pageSizeDp = WIDE_PAGE_SIZE_DP, isActive = true) }
        waitForIdle()
        val video = findVideo()
        val seekBar = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        seekBar.assertIsNotEnabled()
        replacePlayback(video)
        mainClock.advanceTimeBy(POLL_MARGIN_MILLIS)

        seekBar.assertIsEnabled()
        seekBar.performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> setProgress(0.5f) }

        assertEquals(REPLACED_DURATION_SECONDS / 2, video.currentTime)
    }

    @Test
    fun mediaViewerVideoPage_insideScaledParent_scalesVideoWithPage() = runComposeUiTest {
        setContent {
            Box(modifier = Modifier.graphicsLayer(scaleX = 0.5f, scaleY = 0.5f)) {
                VideoPageOverRed(areControlsVisible = false)
            }
        }
        waitForIdle()

        val bounds = findVideo().getBoundingClientRect()

        assertEquals(PAGE_SIZE_DP / 2.0, bounds.width)
        assertEquals(PAGE_SIZE_DP / 2.0, bounds.height)
    }

    @Test
    fun mediaViewerVideoPage_whenLeavingComposition_removesVideoFromPage() = runComposeUiTest {
        var isPageShown by mutableStateOf(true)
        setContent {
            if (isPageShown) {
                VideoPageOverRed(areControlsVisible = false)
            }
        }
        waitForIdle()

        isPageShown = false
        waitForIdle()

        assertNull(document.querySelector(VIDEO_SELECTOR))
    }

    // The controls hide three seconds after playback starts and stay while it is paused.
    private fun ComposeUiTest.assertPlayOfferedAfter(page: @Composable () -> Unit, pause: () -> Unit) {
        setContent { page() }
        waitForIdle()
        replacePlayback(findVideo())
        onAllNodes(hasClickAction())[PLAY_BUTTON_INDEX].performClick()
        mainClock.advanceTimeBy(CONTROLS_HIDDEN_AFTER_MILLIS)
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertDoesNotExist()

        pause()
        waitForIdle()

        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertExists()
    }

    private fun findVideo(): HTMLVideoElement =
        // The page under test adds exactly this element, so a missing one fails the test here.
        document.querySelector(VIDEO_SELECTOR)!!.unsafeCast<HTMLVideoElement>()

    // The red backdrop makes both outcomes visible in a capture: a cleared page area has no colour
    // at all, a black page area hides the red.
    @Composable
    private fun VideoPageOverRed(
        areControlsVisible: Boolean,
        pageSizeDp: Int = PAGE_SIZE_DP,
        isActive: Boolean = false,
        isPlaybackPaused: Boolean = false,
    ) {
        Box(modifier = Modifier.size(pageSizeDp.dp).background(color = Color.Red)) {
            MediaViewerVideoPage(
                mediaId = MEDIA_ID,
                videoUrl = VIDEO_URL,
                videoContentDescription = VIDEO_CONTENT_DESCRIPTION,
                arePlayerControlsVisible = areControlsVisible,
                isActive = isActive,
                isPlaybackPaused = isPlaybackPaused,
            )
        }
    }

    private companion object {
        const val MEDIA_ID = 7
        const val VIDEO_URL = "collage.mp4"
        const val VIDEO_CONTENT_DESCRIPTION = "collage"
        const val VIDEO_SELECTOR = "video[data-media-id='$MEDIA_ID']"
        const val PAGE_SIZE_DP = 120
        const val WIDE_PAGE_SIZE_DP = 400
        const val REPLACED_DURATION_SECONDS = 20.0

        // The first clickable node is the page area that brings the controls back.
        const val PLAY_BUTTON_INDEX = 1
        const val CLICK_DEBOUNCE_MILLIS = 700L
        const val CONTROLS_HIDDEN_AFTER_MILLIS = 5000L
        const val POLL_MARGIN_MILLIS = 500L
        const val Z_INDEX_BEHIND_CANVAS = "-1"
        const val POINTER_EVENTS_PROPERTY = "pointer-events"
        const val POINTER_EVENTS_PASSED_THROUGH = "none"
    }
}

// The same shape ComposeViewport(document.body) leaves behind: an open shadow root without a slot.
private fun makeBodyShadowHostWithoutSlot(): Unit = js(
    """
{
    if (!document.body.shadowRoot) {
        document.body.attachShadow({ mode: 'open' });
    }
}
"""
)

private fun isCanvasTransparencyStyleInstalled(): Boolean = js(
    """
{
    var styles = document.head.querySelectorAll('style');
    for (var index = 0; index < styles.length; index++) {
        if (styles[index].textContent.indexOf('canvas{background:transparent !important;}') >= 0) return true;
    }
    return false;
}
"""
)

// The test video file does not exist, so the element gets playback values of its own.
private fun replacePlayback(video: HTMLVideoElement): Unit = js(
    """
{
    var state = { paused: true, currentTime: 0 };
    Object.defineProperty(video, 'duration', { get: function () { return 20; } });
    Object.defineProperty(video, 'paused', { get: function () { return state.paused; } });
    Object.defineProperty(video, 'currentTime', {
        get: function () { return state.currentTime; },
        set: function (seconds) { state.currentTime = seconds; }
    });
    video.play = function () { state.paused = false; return Promise.resolve(); };
    video.pause = function () { state.paused = true; };
}
"""
)
