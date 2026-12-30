package core.platerecognition.manager

import core.platerecognition.PlateRecognitionConfig
import core.platerecognition.engine.PlateRecognitionEngines
import java.util.concurrent.atomic.AtomicBoolean

/** One analyzer's right to use the models of [PlateRecognitionModelManager]. Closing it keeps the models loaded. */
internal class PlateRecognitionModelSession(
    val engines: PlateRecognitionEngines,
    val preparedConfig: PlateRecognitionConfig,
    private val onRelease: () -> Unit,
) : AutoCloseable {
    private val isClosed = AtomicBoolean(false)

    override fun close() {
        if (isClosed.compareAndSet(false, true)) {
            onRelease()
        }
    }
}
