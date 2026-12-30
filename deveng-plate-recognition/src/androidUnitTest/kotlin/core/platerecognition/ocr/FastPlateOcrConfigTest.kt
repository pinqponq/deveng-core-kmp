package core.platerecognition.ocr

import core.platerecognition.onnx.OnnxExecutionProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class FastPlateOcrConfigTest {

    @Test
    fun create_withoutArguments_usesTheDefaultSettings() {
        val config = FastPlateOcrConfig()

        assertEquals(0.90f, config.confidenceThreshold)
        assertEquals(OnnxExecutionProvider.CPU, config.executionProvider)
        assertEquals(1, config.xnnpackThreads)
        assertEquals(2, config.intraOperatorThreads)
        assertEquals(1, config.interOperatorThreads)
    }

    @Test
    fun create_withArguments_keepsThem() {
        val config = FastPlateOcrConfig(
            confidenceThreshold = 0.85f,
            executionProvider = OnnxExecutionProvider.XNNPACK,
            xnnpackThreads = 3,
            intraOperatorThreads = 4,
            interOperatorThreads = 2,
        )

        assertEquals(0.85f, config.confidenceThreshold)
        assertEquals(OnnxExecutionProvider.XNNPACK, config.executionProvider)
        assertEquals(3, config.xnnpackThreads)
        assertEquals(4, config.intraOperatorThreads)
        assertEquals(2, config.interOperatorThreads)
    }
}
