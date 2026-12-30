package core.platerecognition.onnx

import ai.onnxruntime.OrtException
import core.util.CustomLogger

/** Opens a model with [options] and tries once more on the CPU when another execution provider cannot open it. */
internal fun <T> openWithCpuFallback(
    modelName: String,
    options: OnnxSessionOptions,
    openSession: (OnnxSessionOptions) -> T,
): T {
    if (options.executionProvider == OnnxExecutionProvider.CPU) return openSession(options)

    return try {
        openSession(options)
    } catch (error: OrtException) {
        CustomLogger.log(
            "Plate recognition: ${options.executionProvider} could not open $modelName, using CPU. ${error.stackTraceToString()}",
        )

        openSession(options.copy(executionProvider = OnnxExecutionProvider.CPU))
    }
}
