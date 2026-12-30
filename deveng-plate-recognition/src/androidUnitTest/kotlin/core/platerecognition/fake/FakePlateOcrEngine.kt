package core.platerecognition.fake

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.engine.PlateOcrEngine
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.ocr.model.FastPlateOcrResult
import core.platerecognition.ocr.region.OcrBoundingBoxPadding

/** Returns [results] in order. */
internal class FakePlateOcrEngine(
    results: List<FastPlateOcrResult> = emptyList(),
    private val onRecognize: (callCount: Int) -> Unit = {},
) : PlateOcrEngine {
    private val remainingResults = ArrayDeque(results)

    @Volatile
    var recognizeCount = 0
        private set

    @Volatile
    var closeCount = 0
        private set

    override fun recognize(
        frame: AndroidCameraFrame,
        boundingBox: PlateBoundingBox,
        padding: OcrBoundingBoxPadding,
    ): FastPlateOcrResult {
        recognizeCount++
        frame.releaseAfterRead()
        onRecognize(recognizeCount)
        return remainingResults.removeFirst()
    }

    override fun close() {
        closeCount++
    }
}
