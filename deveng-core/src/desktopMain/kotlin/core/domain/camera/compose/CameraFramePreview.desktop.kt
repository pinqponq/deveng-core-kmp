package core.domain.camera.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import core.domain.camera.controller.CameraController

@Composable
internal actual fun rememberCameraFrameAspectRatio(controller: CameraController): Float? {
    val aspectRatio by produceState<Float?>(initialValue = null, controller) {
        controller.getFrameFlow().collect { frame -> value = frame.width.toFloat() / frame.height }
    }
    return aspectRatio
}

@Composable
internal actual fun rememberCameraOpenFailure(controller: CameraController): Throwable? = null

@Composable
internal actual fun CameraFrameSurface(controller: CameraController, modifier: Modifier) {
    CameraPreviewView(controller = controller, modifier = modifier)
}
