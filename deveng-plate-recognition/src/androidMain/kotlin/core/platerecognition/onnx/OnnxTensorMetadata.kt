package core.platerecognition.onnx

internal data class OnnxTensorMetadata(
    val name: String,
    val shape: List<Long>,
)
