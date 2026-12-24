@file:OptIn(ExperimentalForeignApi::class)

package core.domain.camera.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import core.domain.camera.controller.CameraController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.UIKit.UIScreen

@Composable
internal actual fun rememberCameraFrameAspectRatio(controller: CameraController): Float? =
    // Read again when the window changes, which a rotation does.
    remember(LocalWindowInfo.current.containerSize) {
        UIScreen.mainScreen.bounds.useContents {
            phoneCameraFrameAspectRatio(screenWidth = size.width.toInt(), screenHeight = size.height.toInt())
        }
    }

@Composable
internal actual fun rememberCameraOpenFailure(controller: CameraController): Throwable? = null

@Composable
internal actual fun CameraFrameSurface(controller: CameraController, modifier: Modifier) {
    CameraPreviewView(controller = controller, modifier = modifier)
}
