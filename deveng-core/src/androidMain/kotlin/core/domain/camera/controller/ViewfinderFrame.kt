package core.domain.camera.controller

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Size
import androidx.camera.view.PreviewView
import androidx.lifecycle.Observer
import core.domain.camera.enums.ImageFormat
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.math.min
import kotlin.math.roundToInt

private const val FULL_ENCODING_QUALITY = 100

/** Returns once the viewfinder shows the camera picture. After a rebind the viewfinder is empty for a moment. */
internal suspend fun PreviewView.awaitStreaming() {
    if (previewStreamState.value == PreviewView.StreamState.STREAMING) return
    suspendCancellableCoroutine { continuation ->
        val streamStateObserver = object : Observer<PreviewView.StreamState> {
            override fun onChanged(value: PreviewView.StreamState) {
                if (value != PreviewView.StreamState.STREAMING) return
                previewStreamState.removeObserver(this)
                if (continuation.isActive) continuation.resume(Unit)
            }
        }
        previewStreamState.observeForever(streamStateObserver)
        continuation.invokeOnCancellation { post { previewStreamState.removeObserver(streamStateObserver) } }
    }
}

/**
 * Where the camera picture is inside a [PreviewView] of [viewSize] with [PreviewView.ScaleType.FIT_END]: the whole
 * picture is visible and touches the bottom right corner. [streamSize] is the size before [streamRotationDegrees] is applied.
 */
internal fun viewfinderBounds(viewSize: Size, streamSize: Size, streamRotationDegrees: Int): Rect {
    val isStreamSideways = streamRotationDegrees % 180 != 0
    val pictureWidth = if (isStreamSideways) streamSize.height else streamSize.width
    val pictureHeight = if (isStreamSideways) streamSize.width else streamSize.height
    val scale = min(viewSize.width / pictureWidth.toFloat(), viewSize.height / pictureHeight.toFloat())
    val visibleWidth = (pictureWidth * scale).roundToInt().coerceAtMost(viewSize.width)
    val visibleHeight = (pictureHeight * scale).roundToInt().coerceAtMost(viewSize.height)
    return Rect(
        viewSize.width - visibleWidth,
        viewSize.height - visibleHeight,
        viewSize.width,
        viewSize.height,
    )
}

internal fun Bitmap.toPhotoBytes(imageFormat: ImageFormat): ByteArray {
    val compressFormat = when (imageFormat) {
        ImageFormat.JPEG -> Bitmap.CompressFormat.JPEG
        ImageFormat.PNG -> Bitmap.CompressFormat.PNG
    }
    return ByteArrayOutputStream().use { output ->
        check(compress(compressFormat, FULL_ENCODING_QUALITY, output)) { "The viewfinder frame could not be encoded." }
        output.toByteArray()
    }
}
