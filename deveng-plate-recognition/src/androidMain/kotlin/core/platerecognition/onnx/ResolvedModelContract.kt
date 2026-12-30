package core.platerecognition.onnx

internal data class ResolvedModelContract(
    val input: ResolvedTensorContract,
    val output: ResolvedTensorContract,
) {
    companion object {
        /** Reads the first input and output of the model. A model with a dynamic batch size gets a batch of one. */
        fun resolveSingleBatch(metadata: OnnxModelMetadata) = ResolvedModelContract(
            input = resolveSingleBatch(metadata.inputs.first()),
            output = resolveSingleBatch(metadata.outputs.first()),
        )

        private fun resolveSingleBatch(tensor: OnnxTensorMetadata) = ResolvedTensorContract(
            name = tensor.name,
            shape = listOf(1L) + tensor.shape.drop(1),
        )
    }
}
