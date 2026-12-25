package core.domain.camera.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import core.domain.camera.controller.CameraController

/**
 * Stateless camera preview composable for the new Compose-first API.
 * This is a pure rendering component that displays the camera feed from a [CameraController].
 *
 * **Default behavior:** Double-tap on the preview switches between front and back camera
 * (Android and iOS); on other platforms the gesture is a no-op.
 *
 * **Usage with new API:**
 * ```kotlin
 * val cameraState by rememberCameraKState()
 *
 * when (val state = cameraState) {
 *     is CameraKState.Ready -> {
 *         CameraPreviewView(
 *             controller = state.controller,
 *             modifier = Modifier.fillMaxSize()
 *         )
 *     }
 *     else -> {}
 * }
 * ```
 *
 * @param controller The initialized camera controller.
 * @param modifier Modifier to be applied to the preview.
 */
@Composable
expect fun CameraPreviewView(controller: CameraController, modifier: Modifier = Modifier)

/**
 * [CameraPreviewView] that shows [placeholder] while the camera shows no picture: from the moment the preview opens
 * until the first picture arrives, and again while the camera restarts, for example after a lens switch.
 *
 * @param controller The initialized camera controller.
 * @param modifier Modifier to be applied to the preview.
 * @param placeholder Content drawn over the preview area while there is no picture.
 */
@Composable
fun CameraPreviewView(
    controller: CameraController,
    modifier: Modifier = Modifier,
    placeholder: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier) {
        // A new controller starts with a new preview, so the picture of the old camera does not count for it.
        key(controller) {
            var isPictureVisible by remember { mutableStateOf(false) }

            ObservedCameraPreview(
                controller = controller,
                modifier = Modifier.fillMaxSize(),
                onPictureVisibilityChange = { isPictureVisible = it },
            )

            if (!isPictureVisible) placeholder()
        }
    }
}

@Composable
internal expect fun ObservedCameraPreview(
    controller: CameraController,
    modifier: Modifier,
    onPictureVisibilityChange: (isPictureVisible: Boolean) -> Unit,
)
