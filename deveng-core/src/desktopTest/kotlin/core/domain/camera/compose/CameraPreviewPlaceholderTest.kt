@file:OptIn(ExperimentalTestApi::class)

package core.domain.camera.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import core.domain.camera.controller.CameraController
import core.domain.camera.controller.DesktopCameraControllerBuilder
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import core.presentation.theme.AppTheme
import java.awt.image.BufferedImage
import kotlin.test.Test

class CameraPreviewPlaceholderTest {

    @Test
    fun previewView_beforeTheFirstPicture_showsThePlaceholder() = runComposeUiTest {
        setContent { PreviewView(controller = cameraController()) }

        onNodeWithTag(PLACEHOLDER_TAG).assertIsDisplayed()
    }

    @Test
    fun previewView_firstPictureArrives_replacesThePlaceholder() = runComposeUiTest {
        val controller = cameraController()
        setContent { PreviewView(controller = controller) }

        controller.deliverPicture()

        waitUntilPlaceholderIsGone()
        onNodeWithContentDescription(CAMERA_PICTURE_DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun previewView_newController_showsThePlaceholderAgain() = runComposeUiTest {
        val firstController = cameraController()
        var controller by mutableStateOf(firstController)
        setContent { PreviewView(controller = controller) }
        firstController.deliverPicture()
        waitUntilPlaceholderIsGone()

        controller = cameraController()
        waitForIdle()

        onNodeWithTag(PLACEHOLDER_TAG).assertIsDisplayed()

        controller.deliverPicture()

        waitUntilPlaceholderIsGone()
    }

    @Test
    fun defaultPreview_withPlaceholder_showsItUntilTheFirstPicture() = runComposeUiTest {
        val controller = cameraController()
        setContent {
            AppTheme {
                DefaultCameraPreview(
                    controller = controller,
                    onImageCaptured = {},
                    previewPlaceholder = { Placeholder() },
                )
            }
        }

        onNodeWithTag(PLACEHOLDER_TAG).assertIsDisplayed()

        controller.deliverPicture()

        waitUntilPlaceholderIsGone()
    }

    @Test
    fun defaultPreview_withoutPlaceholder_showsTheCameraPicture() = runComposeUiTest {
        val controller = cameraController()
        setContent { AppTheme { DefaultCameraPreview(controller = controller, onImageCaptured = {}) } }

        controller.deliverPicture()

        waitUntil { onAllNodes(hasContentDescription(CAMERA_PICTURE_DESCRIPTION)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun ComposeUiTest.waitUntilPlaceholderIsGone() =
        waitUntil { onAllNodesWithTag(PLACEHOLDER_TAG).fetchSemanticsNodes().isEmpty() }

    @Composable
    private fun PreviewView(controller: CameraController) {
        CameraPreviewView(controller = controller, modifier = Modifier.fillMaxSize()) { Placeholder() }
    }

    @Composable
    private fun Placeholder() {
        Box(Modifier.fillMaxSize().testTag(PLACEHOLDER_TAG))
    }

    private fun CameraController.deliverPicture() {
        getFrameChannel().trySend(BufferedImage(PICTURE_EDGE, PICTURE_EDGE, BufferedImage.TYPE_INT_RGB))
    }

    private fun cameraController(): CameraController = DesktopCameraControllerBuilder()
        .setImageFormat(ImageFormat.JPEG)
        .setDirectory(Directory.PICTURES)
        .build()

    private companion object {
        const val PLACEHOLDER_TAG = "placeholder"
        const val CAMERA_PICTURE_DESCRIPTION = "Camera Preview"
        const val PICTURE_EDGE = 8
    }
}
