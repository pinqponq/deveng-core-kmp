@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalTestApi::class)

package core.domain.camera.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import core.domain.camera.controller.CameraController
import core.domain.camera.controller.WasmCameraControllerBuilder
import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.AfterTest
import kotlin.test.Test
import org.w3c.dom.HTMLMediaElement
import org.w3c.dom.HTMLVideoElement

class CameraPreviewPlaceholderWasmJsTest {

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
    fun previewView_beforeTheFirstPicture_showsThePlaceholder() = runComposeUiTest {
        setPreviewContent()

        onNodeWithTag(PLACEHOLDER_TAG).assertIsDisplayed()
    }

    @Test
    fun previewView_openedWhileTheCameraStreams_showsNoPlaceholder() = runComposeUiTest {
        changeVideoState(controller.video, HTMLMediaElement.HAVE_CURRENT_DATA, "loadeddata")

        setPreviewContent()

        onNodeWithTag(PLACEHOLDER_TAG).assertDoesNotExist()
    }

    @Test
    fun previewView_streamReplaced_showsThePlaceholderUntilTheNextPicture() = runComposeUiTest {
        setPreviewContent()
        changeVideoState(controller.video, HTMLMediaElement.HAVE_CURRENT_DATA, "loadeddata")
        waitForIdle()
        onNodeWithTag(PLACEHOLDER_TAG).assertDoesNotExist()

        changeVideoState(controller.video, HTMLMediaElement.HAVE_NOTHING, "emptied")
        waitForIdle()

        onNodeWithTag(PLACEHOLDER_TAG).assertIsDisplayed()
    }

    private fun ComposeUiTest.setPreviewContent() {
        setContent {
            CameraPreviewView(controller = controller, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().testTag(PLACEHOLDER_TAG))
            }
        }
        waitForIdle()
    }

    private companion object {
        const val PLACEHOLDER_TAG = "placeholder"
    }
}

private fun changeVideoState(video: HTMLVideoElement, readyState: Short, event: String): Unit = js(
    """
{
    Object.defineProperty(video, 'readyState', { value: readyState, configurable: true });
    video.dispatchEvent(new Event(event));
}
"""
)
