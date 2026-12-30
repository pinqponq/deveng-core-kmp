package core.platerecognition.fake

import android.graphics.PixelFormat
import androidx.camera.core.ImageInfo
import androidx.camera.core.ImageProxy
import core.domain.camera.analysis.AndroidCameraFrame
import java.lang.reflect.Method
import java.lang.reflect.Proxy

/** A camera frame without pixels. Reading its size after it was released fails, as on a real device. */
internal fun fakeCameraFrame(width: Int = 640, height: Int = 360, rotationDegrees: Int = 0): AndroidCameraFrame {
    var isReleased = false
    val imageInfo = proxy<ImageInfo> { method ->
        when (method.name) {
            "getTimestamp" -> 1L
            "getRotationDegrees" -> rotationDegrees
            else -> 0
        }
    }

    val imageProxy = proxy<ImageProxy> { method ->
        if (method.name == "close") {
            isReleased = true
            return@proxy null
        }

        check(!isReleased) { "${method.name} was called on a released frame." }
        when (method.name) {
            "getWidth" -> width
            "getHeight" -> height
            "getFormat" -> PixelFormat.RGBA_8888
            "getImageInfo" -> imageInfo
            else -> null
        }
    }

    return AndroidCameraFrame(imageProxy)
}

private inline fun <reified T> proxy(crossinline answer: (Method) -> Any?): T = Proxy.newProxyInstance(
    T::class.java.classLoader,
    arrayOf(T::class.java),
) { _, method, _ -> answer(method) } as T
