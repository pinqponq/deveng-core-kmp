package core.domain.camera.controller

import core.domain.camera.result.ImageCaptureResult
import core.domain.camera.result.PhotoCaptureTimeoutException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.seconds

class PhotoCaptureCompletionTest {

    private val photo = ImageCaptureResult.Success(byteArray = byteArrayOf(1, 2, 3))
    private var finishedCaptureCount = 0
    private lateinit var completion: PhotoCaptureCompletion

    @Test
    fun complete_withAPhoto_returnsItAndFinishesOnce() = runTest {
        val result = takePicture { completion.complete(photo) }

        assertSame(photo, result)
        assertEquals(1, finishedCaptureCount)
    }

    @Test
    fun complete_calledTwice_keepsTheFirstResult() = runTest {
        val result = takePicture {
            completion.complete(photo)
            completion.complete(ImageCaptureResult.Error(IllegalStateException("Camera is closed.")))
        }

        assertSame(photo, result)
        assertEquals(1, finishedCaptureCount)
    }

    @Test
    fun complete_afterTheCaptureTimedOut_finishesOnceAndDropsTheLatePhoto() = runTest {
        val result = takePictureWithin(timeout = 3.seconds, takePicture = { takePicture() })

        completion.complete(photo)

        val error = assertIs<ImageCaptureResult.Error>(result)
        assertIs<PhotoCaptureTimeoutException>(error.exception)
        assertEquals(1, finishedCaptureCount)
    }

    private suspend fun takePicture(answer: () -> Unit = {}): ImageCaptureResult =
        suspendCancellableCoroutine { continuation ->
            completion = PhotoCaptureCompletion(
                continuation = continuation,
                onCaptureFinished = { finishedCaptureCount++ },
            )
            answer()
        }
}
