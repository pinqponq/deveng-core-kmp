package core.platerecognition.nanodet

import core.platerecognition.nanodet.model.NanoDetModelContract
import core.platerecognition.onnx.OnnxExecutionProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class NanoDetConfigTest {
    @Test
    fun modelContract_ofTheReferenceDetector_hasItsChannelsAndStrides() {
        assertEquals(33, NanoDetModelContract.OUTPUT_CHANNELS)
        assertEquals(7, NanoDetModelContract.MAX_REGRESSION_DISTANCE)
        assertEquals(listOf(8, 16, 32, 64), NanoDetModelContract.strides)
    }

    @Test
    fun create_withoutArguments_usesTheReferenceDetectorSettings() {
        val config = NanoDetConfig()

        assertEquals(0.50f, config.confidenceThreshold)
        assertEquals(OnnxExecutionProvider.XNNPACK, config.executionProvider)
        assertEquals(3, config.xnnpackThreads)
    }
}
