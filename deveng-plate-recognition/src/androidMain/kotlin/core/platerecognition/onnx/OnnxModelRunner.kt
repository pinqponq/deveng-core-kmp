package core.platerecognition.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Runs a model that has one input and one output.
 *
 * [inputBuffer] and [outputBuffer] are the memory of the tensors themselves, so a run copies and
 * allocates no tensor data. The class is not thread-safe.
 */
internal class OnnxModelRunner private constructor(
    private val modelSession: OnnxModelSession,
    private val inputTensor: OnnxTensor,
    private val outputTensor: OnnxTensor,
    val contract: ResolvedModelContract,
    val inputBuffer: FloatBuffer,
    val outputBuffer: FloatBuffer,
) : AutoCloseable {
    private val inputFeed = mapOf(contract.input.name to inputTensor)
    private val pinnedOutput = mapOf(contract.output.name to outputTensor)

    fun run() {
        modelSession.session.run(inputFeed, pinnedOutput).close()
    }

    /** Runs once on an empty input, because the first run of a session is much slower than the later ones. */
    fun warmUp() {
        inputBuffer.clear()
        while (inputBuffer.hasRemaining()) {
            inputBuffer.put(0f)
        }

        inputBuffer.rewind()
        run()
    }

    override fun close() {
        outputTensor.close()
        inputTensor.close()
        modelSession.close()
    }

    companion object {
        /** Opens the model and closes it again when [createEngine] fails, for example on a model of another kind. */
        fun <T> openFor(modelFile: File, options: OnnxSessionOptions, createEngine: (OnnxModelRunner) -> T): T {
            val modelRunner = open(modelFile = modelFile, options = options)
            return try {
                createEngine(modelRunner)
            } catch (error: Throwable) {
                modelRunner.close()
                throw error
            }
        }

        private fun open(modelFile: File, options: OnnxSessionOptions): OnnxModelRunner {
            val modelSession = openWithCpuFallback(modelName = modelFile.name, options = options) { sessionOptions ->
                OnnxModelSession.open(modelFile = modelFile, options = sessionOptions)
            }

            var inputTensor: OnnxTensor? = null
            var outputTensor: OnnxTensor? = null
            return try {
                val contract = ResolvedModelContract.resolveSingleBatch(modelSession.metadata)
                val inputBuffer = allocateFloatBuffer(contract.input.valueCount)
                val outputBuffer = allocateFloatBuffer(contract.output.valueCount)
                inputTensor = createTensor(buffer = inputBuffer, contract = contract.input)
                outputTensor = createTensor(buffer = outputBuffer, contract = contract.output)
                OnnxModelRunner(
                    modelSession = modelSession,
                    inputTensor = inputTensor,
                    outputTensor = outputTensor,
                    contract = contract,
                    inputBuffer = inputBuffer,
                    outputBuffer = outputBuffer,
                )
            } catch (error: Throwable) {
                outputTensor?.close()
                inputTensor?.close()
                modelSession.close()
                throw error
            }
        }

        private fun createTensor(buffer: FloatBuffer, contract: ResolvedTensorContract): OnnxTensor =
            OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), buffer, contract.shape.toLongArray())

        /** ONNX Runtime uses a direct buffer in place and copies any other buffer. */
        private fun allocateFloatBuffer(floatCount: Int): FloatBuffer = ByteBuffer
            .allocateDirect(floatCount * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
    }
}
