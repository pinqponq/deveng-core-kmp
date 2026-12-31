package core.domain.camera.controller.fake

import org.bytedeco.javacv.Frame
import org.bytedeco.javacv.FrameGrabber
import java.nio.ByteBuffer

/** Reuses one frame for every picture on purpose, because a real camera does the same. */
internal class FakeWebcam(private val frameIntervalMillis: Long) : FrameGrabber() {
    private val frame = Frame(WIDTH, HEIGHT, Frame.DEPTH_UBYTE, CHANNEL_COUNT)
    private var brightness = 0

    override fun start() = Unit

    override fun grab(): Frame {
        Thread.sleep(frameIntervalMillis)
        brightness = brightness % MAX_BRIGHTNESS + 1
        val pixels = frame.image.first() as ByteBuffer
        for (index in 0 until pixels.capacity()) pixels.put(index, brightness.toByte())
        return frame
    }

    override fun trigger() = Unit

    override fun stop() = Unit

    override fun release() = Unit

    private companion object {
        const val WIDTH = 320
        const val HEIGHT = 180
        const val CHANNEL_COUNT = 3
        const val MAX_BRIGHTNESS = 255
    }
}
