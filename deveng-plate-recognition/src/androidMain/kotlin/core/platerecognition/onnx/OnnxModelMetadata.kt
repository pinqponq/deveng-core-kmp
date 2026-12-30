package core.platerecognition.onnx

internal data class OnnxModelMetadata(
    val inputs: List<OnnxTensorMetadata>,
    val outputs: List<OnnxTensorMetadata>
)
