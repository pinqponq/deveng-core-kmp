package core.domain.camera.controller

import core.domain.camera.result.ImageCaptureResult
import core.domain.camera.result.PhotoCaptureTimeoutException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class TimedPhotoCaptureTest {

    private val photo = ImageCaptureResult.Success(byteArray = byteArrayOf(1, 2, 3))

    @Test
    fun takePictureWithin_withoutAnAnswer_returnsATimeoutErrorAfterTheTimeout() = runTest {
        val result = takePictureWithin(timeout = TIMEOUT, takePicture = { awaitCancellation() })

        val error = assertIs<ImageCaptureResult.Error>(result)
        assertEquals(TIMEOUT, assertIs<PhotoCaptureTimeoutException>(error.exception).timeout)
        assertEquals(TIMEOUT.inWholeMilliseconds, currentTime)
    }

    @Test
    fun takePictureWithin_withAPhotoBeforeTheTimeout_returnsThePhoto() = runTest {
        val result = takePictureWithin(
            timeout = TIMEOUT,
            takePicture = {
                delay(TIMEOUT - 1.milliseconds)
                photo
            },
        )

        assertSame(photo, result)
    }

    @Test
    fun takePictureWithin_withoutATimeout_waitsForThePhoto() = runTest {
        val result = takePictureWithin(
            timeout = null,
            takePicture = {
                delay(TIMEOUT * 10)
                photo
            },
        )

        assertSame(photo, result)
    }

    @Test
    fun takeQueuedPicture_withASlowCamera_callsOnCaptureQueuedBetweenTheRequestAndTheResult() = runTest {
        val calls = mutableListOf<String>()

        val result = takeQueuedPicture(
            onCaptureQueued = { calls += "queued" },
            takePicture = {
                calls += "requested"
                delay(TIMEOUT)
                calls += "answered"
                photo
            },
        )

        assertEquals(listOf("requested", "queued", "answered"), calls)
        assertSame(photo, result)
    }

    @Test
    fun takeQueuedPicture_withACaptureThatThrows_throwsTheSameErrorAfterOnCaptureQueued() = runTest {
        var isQueued = false

        val thrown = assertFailsWith<IllegalStateException> {
            takeQueuedPicture(
                onCaptureQueued = { isQueued = true },
                takePicture = { throw IllegalStateException(CAPTURE_ERROR) },
            )
        }

        assertEquals(CAPTURE_ERROR, thrown.message)
        assertEquals(true, isQueued)
    }

    private companion object {
        val TIMEOUT = 3.seconds
        const val CAPTURE_ERROR = "Camera closed"
    }
}
