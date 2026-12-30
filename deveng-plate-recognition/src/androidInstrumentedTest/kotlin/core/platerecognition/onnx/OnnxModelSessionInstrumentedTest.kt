package core.platerecognition.onnx

import ai.onnxruntime.OrtException
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertFailsWith

@RunWith(AndroidJUnit4::class)
class OnnxModelSessionInstrumentedTest {

    @Test
    fun open_withAMissingFile_fails() {
        val missingFile = File("missing.onnx")

        assertFailsWith<OrtException> {
            OnnxModelSession.open(modelFile = missingFile, options = SESSION_OPTIONS)
        }
    }

    @Test
    fun open_withAFileThatIsNoModel_fails() {
        withTemporaryDirectory { directory ->
            val invalidModel = File(directory, "invalid.onnx").apply { writeText("not-an-onnx-model") }

            assertFailsWith<OrtException> {
                OnnxModelSession.open(modelFile = invalidModel, options = SESSION_OPTIONS)
            }
        }
    }

    private fun withTemporaryDirectory(block: (File) -> Unit) {
        val directory = File.createTempFile("onnx-model-session-test", null).apply { delete(); mkdirs() }
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    private companion object {
        val SESSION_OPTIONS = OnnxSessionOptions(
            executionProvider = OnnxExecutionProvider.CPU,
            xnnpackThreads = 1,
            intraOperatorThreads = 1,
            interOperatorThreads = 1,
        )
    }
}
