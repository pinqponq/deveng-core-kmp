package core.platerecognition.onnx

import kotlin.test.Test
import kotlin.test.assertEquals

class ResolvedModelContractTest {
    @Test
    fun resolveSingleBatch_withADynamicBatchSize_usesABatchOfOne() {
        val contract = ResolvedModelContract.resolveSingleBatch(
            OnnxModelMetadata(
                inputs = listOf(OnnxTensorMetadata(name = "input", shape = listOf(-1L, 64L, 128L, 3L))),
                outputs = listOf(OnnxTensorMetadata(name = "plate", shape = listOf(-1L, 10L, 37L))),
            ),
        )

        assertEquals(ResolvedTensorContract(name = "input", shape = listOf(1L, 64L, 128L, 3L)), contract.input)
        assertEquals(ResolvedTensorContract(name = "plate", shape = listOf(1L, 10L, 37L)), contract.output)
        assertEquals(64 * 128 * 3, contract.input.valueCount)
        assertEquals(10 * 37, contract.output.valueCount)
    }
}
