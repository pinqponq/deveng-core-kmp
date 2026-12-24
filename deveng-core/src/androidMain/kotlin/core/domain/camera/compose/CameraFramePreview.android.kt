package core.domain.camera.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import core.domain.camera.controller.CameraController

@Composable
internal actual fun rememberCameraFrameAspectRatio(controller: CameraController): Float? = phoneCameraFrameAspectRatio()

@Composable
internal actual fun rememberCameraOpenFailure(controller: CameraController): Throwable? = null

@Composable
internal actual fun CameraFrameSurface(controller: CameraController, modifier: Modifier) {
    CameraPreviewView(controller = controller, modifier = modifier)
}
