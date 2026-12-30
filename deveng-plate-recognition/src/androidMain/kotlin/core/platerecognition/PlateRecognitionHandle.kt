package core.platerecognition

import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One running plate recognition.
 *
 * Closing it stops the results and releases what the recognition holds. The camera preview stays
 * open, and the models of a model manager stay loaded.
 */
interface PlateRecognitionHandle : AutoCloseable {
    /**
     * Can be called from any thread and does not wait. A result or error that is being delivered at that moment can still
     * arrive. Use [closeAndAwait] when nothing may arrive afterwards.
     */
    override fun close()

    /** Closes the handle and waits until its last inference has finished and its models are released. */
    suspend fun closeAndAwait()
}

internal class ManagedPlateRecognitionHandle(
    private val unregister: () -> Unit,
) : PlateRecognitionHandle {
    private val isClosed = AtomicBoolean(false)
    private val closedCompletion = CompletableDeferred<Unit>()

    override fun close() {
        if (isClosed.compareAndSet(false, true)) {
            unregister()
        }
    }

    override suspend fun closeAndAwait() {
        close()
        closedCompletion.await()
    }

    fun markClosed() {
        closedCompletion.complete(Unit)
    }

    /** Drops a result that was still being computed when the handle was closed. */
    fun deliver(
        result: PlateRecognitionResult,
        onPlateRecognized: (PlateRecognitionResult) -> Unit,
        shouldCloseAfterDelivery: Boolean,
    ) {
        if (isClosed.get()) return

        try {
            onPlateRecognized(result)
        } finally {
            if (shouldCloseAfterDelivery) close()
        }
    }

    fun reportError(error: Throwable, onError: (Throwable) -> Unit) {
        if (!isClosed.get()) onError(error)
    }
}
