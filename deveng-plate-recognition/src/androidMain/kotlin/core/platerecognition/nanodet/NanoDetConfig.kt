package core.platerecognition.nanodet

import core.platerecognition.onnx.OnnxExecutionProvider
import core.platerecognition.onnx.OnnxSessionOptions

/**
 * Settings of the detector model.
 *
 * @param confidenceThreshold Lowest confidence, from 0 to 1, that is accepted.
 * @param executionProvider ONNX Runtime backend. A model that XNNPACK cannot open runs on the CPU.
 * @param xnnpackThreads Threads of XNNPACK. The CPU backend does not use it.
 * @param intraOperatorThreads Threads that ONNX Runtime uses inside one operator of the model.
 * @param interOperatorThreads Threads that ONNX Runtime uses to run different operators at the same time.
 */
data class NanoDetConfig(
    val confidenceThreshold: Float = 0.50f,
    val executionProvider: OnnxExecutionProvider = OnnxExecutionProvider.XNNPACK,
    val xnnpackThreads: Int = 3,
    val intraOperatorThreads: Int = 1,
    val interOperatorThreads: Int = 1,
) {
    init {
        require(confidenceThreshold in 0f..1f) { "confidenceThreshold must be between 0 and 1." }
        require(xnnpackThreads > 0) { "xnnpackThreads must be positive." }
        require(intraOperatorThreads > 0) { "intraOperatorThreads must be positive." }
        require(interOperatorThreads > 0) { "interOperatorThreads must be positive." }
    }

    internal fun toSessionOptions() = OnnxSessionOptions(
        executionProvider = executionProvider,
        xnnpackThreads = xnnpackThreads,
        intraOperatorThreads = intraOperatorThreads,
        interOperatorThreads = interOperatorThreads,
    )
}
