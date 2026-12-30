package core.platerecognition.engine

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.ocr.model.FastPlateOcrResult
import core.platerecognition.ocr.region.OcrBoundingBoxPadding

internal interface PlateOcrEngine : AutoCloseable {
    /** Releases [frame] as soon as its pixels are copied, so the caller must not read it afterwards. */
    fun recognize(
        frame: AndroidCameraFrame,
        boundingBox: PlateBoundingBox,
        padding: OcrBoundingBoxPadding,
    ): FastPlateOcrResult

    fun warmUp() {}
}
