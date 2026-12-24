package core.domain.camera.controller

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.util.Size
import androidx.camera.view.PreviewView
import androidx.lifecycle.Observer
import core.domain.camera.enums.ImageFormat
import kotlinx.coroutines.CompletableDeferred
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

private const val FULL_ENCODING_QUALITY = 100

internal val VIEWFINDER_START_TIMEOUT = 2.seconds

/** After the camera is bound the viewfinder is empty for a moment. Call it on the main thread. */
internal suspend fun PreviewView.awaitStreaming() {
    val streamingStarted = CompletableDeferred<Unit>()
    val streamStateObserver = Observer<PreviewView.StreamState> { state ->
        if (state == PreviewView.StreamState.STREAMING) streamingStarted.complete(Unit)
    }
    previewStreamState.observeForever(streamStateObserver)
    try {
        streamingStarted.await()
    } finally {
        previewStreamState.removeObserver(streamStateObserver)
    }
}

/**
 * Where the camera picture is inside a [PreviewView] of [viewSize] with [PreviewView.ScaleType.FIT_END]: the whole
 * picture is visible and touches the bottom right corner, or the bottom left corner in a right-to-left layout. [streamSize] is the size before [streamRotationDegrees] is applied.
 */
internal fun viewfinderBounds(
    viewSize: Size,
    streamSize: Size,
    streamRotationDegrees: Int,
    isRightToLeft: Boolean,
): Rect {
    val isStreamSideways = streamRotationDegrees % 180 != 0
    val pictureWidth = if (isStreamSideways) streamSize.height else streamSize.width
    val pictureHeight = if (isStreamSideways) streamSize.width else streamSize.height
    val scale = min(viewSize.width / pictureWidth.toFloat(), viewSize.height / pictureHeight.toFloat())
    val visibleWidth = (pictureWidth * scale).roundToInt().coerceAtMost(viewSize.width)
    val visibleHeight = (pictureHeight * scale).roundToInt().coerceAtMost(viewSize.height)
    val left = if (isRightToLeft) 0 else viewSize.width - visibleWidth
    return Rect(left, viewSize.height - visibleHeight, left + visibleWidth, viewSize.height)
}

internal fun Bitmap.mirroredHorizontally(): Bitmap {
    val mirror = Matrix().apply { postScale(-1f, 1f) }
    return Bitmap.createBitmap(this, 0, 0, width, height, mirror, false)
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
