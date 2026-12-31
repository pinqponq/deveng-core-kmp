package core.domain.camera.controller.fake

import core.domain.camera.controller.CameraMode
import org.bytedeco.javacv.Frame
import org.bytedeco.javacv.FrameGrabber

internal class FakeCameraModeGrabber(
    private val supportedModeList: List<CameraMode>,
    private val onStart: () -> Unit = {},
) : FrameGrabber() {
    var isReleased = false
        private set

    val mode: CameraMode
        get() = CameraMode(width = imageWidth, height = imageHeight, frameRate = frameRate)

    override fun start() {
        onStart()
        if (mode !in supportedModeList) throw Exception("Input/output error")
    }

    override fun grab(): Frame = Frame()

    override fun trigger() = Unit

    override fun stop() = Unit

    override fun release() {
        isReleased = true
    }
}
