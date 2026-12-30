package core.platerecognition.onnx

import ai.onnxruntime.OrtException
import core.util.CustomLogger
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OnnxCpuFallbackTest {
    private val requestedOptions = mutableListOf<OnnxSessionOptions>()

    @Test
    fun open_withAProviderThatWorks_opensTheModelOnce() {
        openWithCpuFallback(modelName = MODEL_NAME, options = XNNPACK_OPTIONS) { options -> requestedOptions += options }

        assertEquals(listOf(XNNPACK_OPTIONS), requestedOptions)
    }

    @Test
    fun open_withAProviderThatFails_opensTheModelOnTheCpuWithTheSameThreads() {
        openWithCpuFallback(modelName = MODEL_NAME, options = XNNPACK_OPTIONS, openSession = ::openOnCpuOnly)

        assertEquals(listOf(XNNPACK_OPTIONS, CPU_OPTIONS), requestedOptions)
    }

    @Test
    fun open_withAProviderThatFails_logsTheStackTrace() {
        val log = captureLog {
            openWithCpuFallback(modelName = MODEL_NAME, options = XNNPACK_OPTIONS, openSession = ::openOnCpuOnly)
        }

        assertContains(log, MODEL_NAME)
        assertContains(log, PROVIDER_ERROR)
        assertContains(log, "at ${OnnxCpuFallbackTest::class.java.name}.openOnCpuOnly")
    }

    @Test
    fun open_onTheCpuWithABrokenModel_failsWithoutASecondTry() {
        assertFailsWith<OrtException> {
            openWithCpuFallback(modelName = MODEL_NAME, options = CPU_OPTIONS) { options ->
                requestedOptions += options
                throw OrtException("broken model")
            }
        }

        assertEquals(listOf(CPU_OPTIONS), requestedOptions)
    }

    private fun openOnCpuOnly(options: OnnxSessionOptions) {
        requestedOptions += options
        if (options.executionProvider != OnnxExecutionProvider.CPU) throw OrtException(PROVIDER_ERROR)
    }

    private fun captureLog(action: () -> Unit): String {
        val output = ByteArrayOutputStream()
        val originalOutput = System.out
        val wasLoggingEnabled = CustomLogger.isLoggingEnabled
        System.setOut(PrintStream(output))
        CustomLogger.isLoggingEnabled = true
        try {
            action()
        } finally {
            CustomLogger.isLoggingEnabled = wasLoggingEnabled
            System.setOut(originalOutput)
        }

        return output.toString()
    }

    private companion object {
        const val MODEL_NAME = "plate_detector.onnx"
        const val PROVIDER_ERROR = "provider is not supported"
        val XNNPACK_OPTIONS = OnnxSessionOptions(
            executionProvider = OnnxExecutionProvider.XNNPACK,
            xnnpackThreads = 3,
            intraOperatorThreads = 2,
            interOperatorThreads = 1,
        )

        val CPU_OPTIONS = XNNPACK_OPTIONS.copy(executionProvider = OnnxExecutionProvider.CPU)
    }
}
