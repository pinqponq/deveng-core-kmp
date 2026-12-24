package core.domain.camera.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import core.domain.camera.controller.CameraController
import core.util.web.clearCanvas
import core.util.web.onViewportBoundsChange
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event

private val FRAME_SIZE_EVENTS = listOf("loadedmetadata", "resize")

@Composable
internal actual fun rememberCameraFrameAspectRatio(controller: CameraController): Float? {
    var aspectRatio by remember(controller) { mutableStateOf(controller.video.frameAspectRatio()) }
    DisposableEffect(controller) {
        val video = controller.video
        val updateAspectRatio: (Event) -> Unit = { aspectRatio = video.frameAspectRatio() }
        FRAME_SIZE_EVENTS.forEach { event -> video.addEventListener(event, updateAspectRatio) }
        aspectRatio = video.frameAspectRatio()
        onDispose {
            FRAME_SIZE_EVENTS.forEach { event -> video.removeEventListener(event, updateAspectRatio) }
        }
    }
    return aspectRatio
}

@Composable
internal actual fun rememberCameraOpenFailure(controller: CameraController): Throwable? =
    controller.openFailure.collectAsState().value

/**
 * [CameraPreviewView] shows a part of a `<video>` that covers the whole browser window. Here the `<video>` gets the
 * bounds of this composable, so the whole frame is inside them.
 */
@Composable
internal actual fun CameraFrameSurface(controller: CameraController, modifier: Modifier) {
    val density = LocalDensity.current.density
    DisposableEffect(controller) {
        onDispose { controller.updatePreviewBounds(null) }
    }
    Box(
        modifier = modifier
            .clearCanvas()
            .onViewportBoundsChange(density) { bounds -> controller.updatePreviewBounds(bounds) }
    )
}

private fun HTMLVideoElement.frameAspectRatio(): Float? =
    if (videoWidth > 0 && videoHeight > 0) videoWidth.toFloat() / videoHeight else null
