@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalTestApi::class)

package core.domain.camera.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import core.domain.camera.controller.CameraController
import core.domain.camera.controller.WasmCameraControllerBuilder
import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.w3c.dom.HTMLVideoElement

class CameraFramePreviewWasmJsTest {

    private val controller: CameraController = WasmCameraControllerBuilder()
        .setCameraLens(CameraLens.FRONT)
        .setImageFormat(ImageFormat.JPEG)
        .setDirectory(Directory.PICTURES)
        .build()

    @AfterTest
    fun tearDown() {
        controller.cleanup()
    }

    @Test
    fun framePreview_beforeTheFirstPicture_showsNoOverlay() = runComposeUiTest {
        setContent { Preview() }
        waitForIdle()

        onNodeWithTag(OVERLAY_TAG).assertDoesNotExist()
    }

    @Test
    fun framePreview_landscapeCamera_givesPreviewAndOverlayTheShapeOfTheFrame() = runComposeUiTest {
        setContent { Preview() }

        setFrameSize(controller.video, width = 1280, height = 640)
        waitForIdle()

        onNodeWithTag(OVERLAY_TAG).assertWidthIsEqualTo(SPACE_EDGE.dp).assertHeightIsEqualTo((SPACE_EDGE / 2).dp)
        assertEquals("${SPACE_EDGE}px", controller.video.style.width)
        assertEquals("${SPACE_EDGE / 2}px", controller.video.style.height)
    }

    @Test
    fun framePreview_cameraSwitchedToAPortraitFrame_followsTheNewShape() = runComposeUiTest {
        setContent { Preview() }
        setFrameSize(controller.video, width = 1280, height = 640)
        waitForIdle()

        setFrameSize(controller.video, width = 640, height = 1280)
        waitForIdle()

        onNodeWithTag(OVERLAY_TAG).assertWidthIsEqualTo((SPACE_EDGE / 2).dp).assertHeightIsEqualTo(SPACE_EDGE.dp)
    }

    @Test
    fun framePreview_frontCamera_staysMirroredInItsBounds() = runComposeUiTest {
        setContent { Preview() }
        setFrameSize(controller.video, width = 1280, height = 640)
        waitForIdle()

        assertTrue(controller.video.getAttribute("style").orEmpty().contains("scaleX(-1)"))
    }

    @Test
    fun framePreview_browserRefusesTheCamera_isReported() = runComposeUiTest {
        val failures = mutableListOf<Throwable>()
        setContent { Preview(onCameraUnavailable = failures::add) }
        waitForIdle()

        controller.reportOpenFailure(IllegalStateException("refused"))
        waitForIdle()

        assertEquals(listOf<String?>("refused"), failures.map { it.message })
    }

    @Test
    fun framePreview_leavingTheScreen_putsThePreviewBackOverTheWholeWindow() = runComposeUiTest {
        var isShown by mutableStateOf(true)
        setContent { if (isShown) Preview() }
        setFrameSize(controller.video, width = 1280, height = 640)
        waitForIdle()

        isShown = false
        waitForIdle()

        assertEquals("100vw", controller.video.style.width)
    }

    @androidx.compose.runtime.Composable
    private fun Preview(onCameraUnavailable: (Throwable) -> Unit = {}) {
        CameraFramePreview(
            controller = controller,
            modifier = Modifier.size(SPACE_EDGE.dp),
            onCameraUnavailable = onCameraUnavailable,
        ) {
            Box(Modifier.fillMaxSize().testTag(OVERLAY_TAG))
        }
    }

    private companion object {
        const val SPACE_EDGE = 200
        const val OVERLAY_TAG = "overlay"
    }
}

private fun setFrameSize(video: HTMLVideoElement, width: Int, height: Int): Unit = js(
    """
{
    Object.defineProperty(video, 'videoWidth', { value: width, configurable: true });
    Object.defineProperty(video, 'videoHeight', { value: height, configurable: true });
    video.dispatchEvent(new Event('resize'));
}
"""
)
