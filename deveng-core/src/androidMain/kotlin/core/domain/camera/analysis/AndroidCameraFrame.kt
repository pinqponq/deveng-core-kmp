package core.domain.camera.analysis

import androidx.camera.core.ImageProxy
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Read-only view of an Android CameraX frame.
 *
 * The instance is valid only while [CameraFrameAnalyzer.analyze] is running. The camera controller
 * closes the underlying frame after the analyzer returns.
 *
 * @param imageProxy CameraX frame to read.
 */
class AndroidCameraFrame(
    private val imageProxy: ImageProxy,
) {
    private val isReleased = AtomicBoolean(false)

    val width: Int
        get() = imageProxy.width

    val height: Int
        get() = imageProxy.height

    val format: Int
        get() = imageProxy.format

    val rotationDegrees: Int
        get() = imageProxy.imageInfo.rotationDegrees

    val timestamp: Long
        get() = imageProxy.imageInfo.timestamp

    /** Pixel memory of the frame. It must not be read after the frame is released. */
    val planes: Array<ImageProxy.PlaneProxy>
        get() = imageProxy.planes

    /**
     * Gives the frame back to CameraX, so that the camera can reuse its memory while the analyzer still works.
     *
     * Calling it is optional and nothing of the frame can be read afterwards.
     */
    fun releaseAfterRead() {
        if (isReleased.compareAndSet(false, true)) imageProxy.close()
    }
}
