package core.domain.camera.controller

import core.domain.camera.controller.fake.FakeFrameGrabber
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.seconds

class CameraControllerSessionTest {
    private val frameGrabber = FakeFrameGrabber()
    private val controller = CameraController(
        plugins = mutableListOf(),
        imageFormat = ImageFormat.JPEG,
        directory = Directory.PICTURES,
        customGrabber = frameGrabber,
    )

    @Test
    fun stopSession_whileTheCameraOpens_releasesTheCameraWithoutReadingAFrame() = runSessionTest {
        controller.startSession()
        frameGrabber.openingStarted.await()

        controller.stopSession()
        frameGrabber.finishOpening()

        frameGrabber.released.await()
        assertFalse(actual = frameGrabber.firstFrameGrabbed.isCompleted)
    }

    @Test
    fun stopSession_afterTheCameraOpened_releasesTheCamera() = runSessionTest {
        frameGrabber.finishOpening()
        controller.startSession()
        frameGrabber.firstFrameGrabbed.await()

        controller.stopSession()

        frameGrabber.released.await()
    }

    @Test
    fun cleanup_afterStopSession_releasesTheCameraOnce() = runSessionTest {
        frameGrabber.finishOpening()
        controller.startSession()
        frameGrabber.firstFrameGrabbed.await()

        controller.stopSession()
        controller.cleanup()

        assertEquals(expected = 1, actual = frameGrabber.releaseCount)
    }

    @Test
    fun stopSession_whileAFrameIsRead_releasesTheCameraAfterTheFrame() = runSessionTest {
        frameGrabber.holdFrames()
        frameGrabber.finishOpening()
        controller.startSession()
        frameGrabber.firstFrameGrabbed.await()

        val stoppingThread = thread { controller.stopSession() }
        while (stoppingThread.state != Thread.State.BLOCKED && stoppingThread.isAlive) yield()
        frameGrabber.deliverFrame()
        frameGrabber.released.await()

        assertEquals(expected = listOf(FakeFrameGrabber.FRAME_GRABBED, FakeFrameGrabber.RELEASED), actual = frameGrabber.eventList.take(2))
    }

    /** The session runs on real threads, so a camera that is never released must fail the test instead of blocking it. */
    private fun runSessionTest(test: suspend () -> Unit) = runBlocking { withTimeout(timeout = SESSION_TIMEOUT) { test() } }

    private companion object {
        val SESSION_TIMEOUT = 10.seconds
    }
}
