package core.platerecognition.onnx

import ai.onnxruntime.NodeInfo
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

private const val ALLOW_SPINNING_CONFIG_KEY = "session.intra_op.allow_spinning"
private const val XNNPACK_THREAD_COUNT_KEY = "intra_op_num_threads"

/** Owns one file-backed ONNX Runtime session. */
internal class OnnxModelSession private constructor(
    val session: OrtSession,
    val metadata: OnnxModelMetadata,
) : AutoCloseable {
    private val isClosed = AtomicBoolean(false)

    override fun close() {
        if (isClosed.compareAndSet(false, true)) {
            session.close()
        }
    }

    companion object {
        fun open(modelFile: File, options: OnnxSessionOptions): OnnxModelSession {
            val session = createSession(modelFile = modelFile, options = options)
            return try {
                OnnxModelSession(
                    session = session,
                    metadata = OnnxModelMetadata(
                        inputs = readTensorMetadata(session.inputInfo),
                        outputs = readTensorMetadata(session.outputInfo),
                    ),
                )
            } catch (error: Throwable) {
                session.close()
                throw error
            }
        }

        private fun createSession(modelFile: File, options: OnnxSessionOptions): OrtSession =
            OrtSession.SessionOptions().use { sessionOptions ->
                sessionOptions.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
                sessionOptions.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                sessionOptions.setIntraOpNumThreads(options.intraOperatorThreads)
                sessionOptions.setInterOpNumThreads(options.interOperatorThreads)
                // Spinning threads keep the processor busy between two frames, which drains the battery.
                sessionOptions.addConfigEntry(ALLOW_SPINNING_CONFIG_KEY, "0")
                if (options.executionProvider == OnnxExecutionProvider.XNNPACK) {
                    sessionOptions.addXnnpack(mapOf(XNNPACK_THREAD_COUNT_KEY to options.xnnpackThreads.toString()))
                }

                OrtEnvironment.getEnvironment().createSession(modelFile.absolutePath, sessionOptions)
            }

        private fun readTensorMetadata(nodes: Map<String, NodeInfo>): List<OnnxTensorMetadata> =
            nodes.map { (name, node) ->
                OnnxTensorMetadata(name = name, shape = (node.info as TensorInfo).shape.toList())
            }
    }
}
