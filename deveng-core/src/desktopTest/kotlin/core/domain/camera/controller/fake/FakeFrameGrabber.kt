package core.domain.camera.controller.fake

import kotlinx.coroutines.CompletableDeferred
import org.bytedeco.javacv.Frame
import org.bytedeco.javacv.FrameGrabber
import java.util.Collections
import java.util.concurrent.CountDownLatch

internal class FakeFrameGrabber : FrameGrabber() {
    val openingStarted = CompletableDeferred<Unit>()
    val firstFrameGrabbed = CompletableDeferred<Unit>()
    val released = CompletableDeferred<Unit>()

    @Volatile
    var releaseCount = 0
        private set

    val eventList: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val openingAllowed = CountDownLatch(1)
    private var frameAllowed = CountDownLatch(0)

    fun finishOpening() = openingAllowed.countDown()

    fun holdFrames() {
        frameAllowed = CountDownLatch(1)
    }

    fun deliverFrame() = frameAllowed.countDown()

    override fun start() {
        openingStarted.complete(Unit)
        openingAllowed.await()
    }

    override fun grab(): Frame {
        firstFrameGrabbed.complete(Unit)
        frameAllowed.await()
        eventList += FRAME_GRABBED
        return Frame()
    }

    override fun trigger() = Unit

    override fun stop() = Unit

    override fun release() {
        releaseCount++
        eventList += RELEASED
        released.complete(Unit)
    }

    companion object {
        const val FRAME_GRABBED = "frame grabbed"
        const val RELEASED = "released"
    }
}
