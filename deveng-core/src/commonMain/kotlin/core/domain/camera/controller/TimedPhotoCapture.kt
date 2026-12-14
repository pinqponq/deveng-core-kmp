package core.domain.camera.controller

import core.domain.camera.result.ImageCaptureResult
import core.domain.camera.result.PhotoCaptureTimeoutException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration

/**
 * Takes a photo like [CameraController.takePictureToFile], but returns [ImageCaptureResult.Error] with a
 * [PhotoCaptureTimeoutException] when the camera returns neither a photo nor an error within [timeout].
 * A photo that arrives after the timeout is dropped. A null [timeout] waits without a limit.
 */
suspend fun CameraController.takePictureToFile(timeout: Duration?): ImageCaptureResult =
    takePictureWithin(timeout = timeout, takePicture = { takePictureToFile() })

internal suspend fun takePictureWithin(
    timeout: Duration?,
    takePicture: suspend () -> ImageCaptureResult,
): ImageCaptureResult {
    if (timeout == null) return takePicture()
    return withTimeoutOrNull(timeout) { takePicture() }
        ?: ImageCaptureResult.Error(PhotoCaptureTimeoutException(timeout))
}

/**
 * Calls [onCaptureQueued] as soon as the camera has the capture request and before its result is known.
 * The request goes first, so the work in [onCaptureQueued] cannot delay the captured frame.
 */
internal suspend fun takeQueuedPicture(
    onCaptureQueued: () -> Unit,
    takePicture: suspend () -> ImageCaptureResult,
): ImageCaptureResult = supervisorScope {
    val capture = async(start = CoroutineStart.UNDISPATCHED) { takePicture() }
    onCaptureQueued()
    capture.await()
}
