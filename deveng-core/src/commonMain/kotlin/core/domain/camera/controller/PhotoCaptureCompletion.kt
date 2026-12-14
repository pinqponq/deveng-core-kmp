package core.domain.camera.controller

import core.domain.camera.result.ImageCaptureResult
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CancellableContinuation
import kotlin.coroutines.resume

/**
 * Ends one photo capture. The camera can still answer after the capture was cancelled, so
 * [onCaptureFinished] runs only for the first of the two and the later answer is dropped.
 */
internal class PhotoCaptureCompletion(
    private val continuation: CancellableContinuation<ImageCaptureResult>,
    private val onCaptureFinished: () -> Unit,
) {
    private val isFinished = atomic(false)

    init {
        continuation.invokeOnCancellation { finishOnce() }
    }

    fun complete(result: ImageCaptureResult) {
        if (finishOnce()) continuation.resume(result)
    }

    private fun finishOnce(): Boolean {
        if (!isFinished.compareAndSet(expect = false, update = true)) return false
        onCaptureFinished()
        return true
    }
}
