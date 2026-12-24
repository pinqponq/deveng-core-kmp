package core.domain.camera.compose

import core.domain.camera.controller.takePictureWithin
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class PendingPhotoCounterTest {
    private val counter = PendingPhotoCounter()

    @Test
    fun isTapAccepted_whileAPhotoIsPending_isTrueOnlyWithBurstCapture() = runTest {
        val answer = CompletableDeferred<Unit>()
        backgroundScope.launch { counter.countWhile { answer.await() } }
        runCurrent()

        assertFalse(counter.isTapAccepted(isBurstCaptureEnabled = false))
        assertTrue(counter.isTapAccepted(isBurstCaptureEnabled = true))

        answer.complete(Unit)
        runCurrent()
        assertTrue(counter.isTapAccepted(isBurstCaptureEnabled = false))
    }

    @Test
    fun countWhile_withAnAnsweredPhoto_returnsTheAnswer() = runTest {
        assertEquals("photo", counter.countWhile { "photo" })
    }

    @Test
    fun isTapAccepted_afterAPhotoThatThrew_returnsTrue() = runTest {
        assertFailsWith<IllegalStateException> { counter.countWhile { error("Camera closed") } }

        assertTrue(counter.isTapAccepted(isBurstCaptureEnabled = false))
    }

    @Test
    fun isTapAccepted_afterAPhotoThatWasNeverAnswered_returnsTrue() = runTest {
        counter.countWhile { takePictureWithin(timeout = 3.seconds, takePicture = { awaitCancellation() }) }

        assertTrue(counter.isTapAccepted(isBurstCaptureEnabled = false))
    }
}
