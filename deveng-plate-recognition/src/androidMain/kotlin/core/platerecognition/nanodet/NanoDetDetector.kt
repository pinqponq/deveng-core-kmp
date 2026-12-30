package core.platerecognition.nanodet

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.engine.PlateDetectorEngine
import core.platerecognition.nanodet.geometry.FrameCoordinateMapper
import core.platerecognition.nanodet.model.PlateDetectionResult
import core.platerecognition.nanodet.pipeline.NanoDetPostprocessor
import core.platerecognition.nanodet.pipeline.NanoDetPreprocessor
import core.platerecognition.onnx.OnnxModelRunner
import java.io.File

private const val INPUT_HEIGHT_DIMENSION = 2
private const val INPUT_WIDTH_DIMENSION = 3

/** Finds the plate with the highest confidence in a camera frame. */
internal class NanoDetDetector private constructor(
    private val modelRunner: OnnxModelRunner,
) : PlateDetectorEngine {
    private val inputWidth = modelRunner.contract.input.shape[INPUT_WIDTH_DIMENSION].toInt()
    private val inputHeight = modelRunner.contract.input.shape[INPUT_HEIGHT_DIMENSION].toInt()
    private val preprocessor = NanoDetPreprocessor(inputWidth = inputWidth, inputHeight = inputHeight)
    private val postprocessor = NanoDetPostprocessor(inputWidth = inputWidth, inputHeight = inputHeight)

    override fun detect(frame: AndroidCameraFrame): PlateDetectionResult? {
        val transform = preprocessor.preprocessInto(frame = frame, destination = modelRunner.inputBuffer)
        modelRunner.run()
        val detection = postprocessor.decode(predictions = modelRunner.outputBuffer) ?: return null
        return FrameCoordinateMapper.map(detection = detection, transform = transform)
    }

    override fun warmUp() {
        modelRunner.warmUp()
    }

    override fun close() {
        preprocessor.close()
        modelRunner.close()
    }

    companion object {
        fun open(modelFile: File, config: NanoDetConfig): NanoDetDetector =
            OnnxModelRunner.openFor(modelFile = modelFile, options = config.toSessionOptions(), createEngine = ::NanoDetDetector)
    }
}
