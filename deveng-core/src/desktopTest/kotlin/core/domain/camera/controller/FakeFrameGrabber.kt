package core.domain.camera.controller

import kotlinx.coroutines.CompletableDeferred
import org.bytedeco.javacv.Frame
import org.bytedeco.javacv.FrameGrabber
import java.util.concurrent.CountDownLatch

/** A camera whose opening waits until the test lets it finish. */
internal class FakeFrameGrabber : FrameGrabber() {
    val openingStarted = CompletableDeferred<Unit>()
    val firstFrameGrabbed = CompletableDeferred<Unit>()
    val released = CompletableDeferred<Unit>()
    private val openingAllowed = CountDownLatch(1)

    fun finishOpening() = openingAllowed.countDown()

    override fun start() {
        openingStarted.complete(Unit)
        openingAllowed.await()
    }

    override fun grab(): Frame {
        firstFrameGrabbed.complete(Unit)
        return Frame()
    }

    override fun trigger() = Unit

    override fun stop() = Unit

    override fun release() {
        released.complete(Unit)
    }
}
