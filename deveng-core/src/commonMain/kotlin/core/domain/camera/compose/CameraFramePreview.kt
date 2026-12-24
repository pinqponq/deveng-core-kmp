package core.domain.camera.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import core.domain.camera.controller.CameraController

/**
 * Camera preview that shows the whole camera frame, centered in the given space, with nothing cut off.
 *
 * Use it when the user has to see which part of the photo or recording is used later: [frameOverlay] is laid out
 * exactly over the frame, so for example a square as wide as the overlay marks the square in the middle of the file.
 * [CameraPreviewView] fills its space instead and can hide the edges of the frame.
 *
 * On the web and on desktop the shape of the frame is known only after the camera delivers its first picture. Until
 * then neither the preview nor [frameOverlay] is shown. On Android and iOS the camera has to be configured with
 * [core.domain.camera.enums.AspectRatio.RATIO_9_16], which is the default, and with a target resolution of at most
 * 1080 x 1920: for larger photos iOS can switch to 4:3 frames.
 *
 * @param controller The initialized camera controller.
 * @param modifier Modifier to be applied to the space the frame is centered in.
 * @param onCameraUnavailable Called on the web when the browser does not open the camera, for example because the user
 * refused it. On the other platforms a refused camera is reported by [core.presentation.permission.PermissionsController].
 * @param frameOverlay Content drawn over the camera frame, with the size of the frame.
 */
@Composable
fun CameraFramePreview(
    controller: CameraController,
    modifier: Modifier = Modifier,
    onCameraUnavailable: (error: Throwable) -> Unit = {},
    frameOverlay: @Composable BoxScope.() -> Unit = {},
) {
    val frameAspectRatio = rememberCameraFrameAspectRatio(controller)
    val cameraOpenFailure = rememberCameraOpenFailure(controller)
    val currentOnCameraUnavailable by rememberUpdatedState(onCameraUnavailable)
    LaunchedEffect(cameraOpenFailure) { cameraOpenFailure?.let(currentOnCameraUnavailable) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (frameAspectRatio != null) {
            Box(modifier = Modifier.aspectRatio(frameAspectRatio)) {
                CameraFrameSurface(controller = controller, modifier = Modifier.fillMaxSize())
                frameOverlay()
            }
        }
    }
}

/** Width divided by height of the camera frames, or null while it is unknown. */
@Composable
internal expect fun rememberCameraFrameAspectRatio(controller: CameraController): Float?

/** Why the camera could not be opened, or null when it is open or still opening. */
@Composable
internal expect fun rememberCameraOpenFailure(controller: CameraController): Throwable?

@Composable
internal expect fun CameraFrameSurface(controller: CameraController, modifier: Modifier)
