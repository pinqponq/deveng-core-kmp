package core.platerecognition.onnx

internal data class OnnxSessionOptions(
    val executionProvider: OnnxExecutionProvider,
    val xnnpackThreads: Int,
    val intraOperatorThreads: Int,
    val interOperatorThreads: Int,
)
