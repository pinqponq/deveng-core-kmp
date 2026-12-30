package core.platerecognition.ocr

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.engine.PlateOcrEngine
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.ocr.model.FastPlateOcrResult
import core.platerecognition.ocr.pipeline.OcrDecoder
import core.platerecognition.ocr.pipeline.OcrPreprocessor
import core.platerecognition.ocr.region.CapturedCameraFrame
import core.platerecognition.ocr.region.FullFrameCapture
import core.platerecognition.ocr.region.OcrBoundingBoxPadding
import core.platerecognition.onnx.OnnxModelRunner
import java.io.File

private const val INPUT_HEIGHT_DIMENSION = 1
private const val INPUT_WIDTH_DIMENSION = 2

/** Reads the text of one plate with a fast-plate-ocr v5 model. */
internal class FastPlateOcr private constructor(
    private val modelRunner: OnnxModelRunner,
) : PlateOcrEngine {
    private val preprocessor = OcrPreprocessor(
        inputWidth = modelRunner.contract.input.shape[INPUT_WIDTH_DIMENSION].toInt(),
        inputHeight = modelRunner.contract.input.shape[INPUT_HEIGHT_DIMENSION].toInt(),
    )

    override fun recognize(
        frame: AndroidCameraFrame,
        boundingBox: PlateBoundingBox,
        padding: OcrBoundingBoxPadding,
    ): FastPlateOcrResult {
        val fullFrame = readFrame(frame = frame, boundingBox = boundingBox, padding = padding)
        modelRunner.run()
        return OcrDecoder.decode(modelRunner.outputBuffer).copy(fullFrame = fullFrame)
    }

    override fun warmUp() {
        modelRunner.warmUp()
    }

    override fun close() {
        preprocessor.close()
        modelRunner.close()
    }

    private fun readFrame(
        frame: AndroidCameraFrame,
        boundingBox: PlateBoundingBox,
        padding: OcrBoundingBoxPadding,
    ): CapturedCameraFrame = try {
        preprocessor.preprocessInto(
            frame = frame,
            boundingBox = boundingBox,
            destination = modelRunner.inputBuffer,
            padding = padding,
        )

        FullFrameCapture.capture(frame)
    } finally {
        frame.releaseAfterRead()
    }

    companion object {
        fun open(modelFile: File, config: FastPlateOcrConfig): FastPlateOcr =
            OnnxModelRunner.openFor(modelFile = modelFile, options = config.toSessionOptions(), createEngine = ::FastPlateOcr)
    }
}
