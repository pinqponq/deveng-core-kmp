package core.platerecognition.onnx

internal data class ResolvedTensorContract(
    val name: String,
    val shape: List<Long>,
) {
    val valueCount: Int
        get() = shape.fold(initial = 1L) { count, dimension -> count * dimension }.toInt()
}
