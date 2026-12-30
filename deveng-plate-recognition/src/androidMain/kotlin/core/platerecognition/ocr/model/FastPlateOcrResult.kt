package core.platerecognition.ocr.model

import core.platerecognition.ocr.region.CapturedCameraFrame

internal data class FastPlateOcrResult(
    val plateText: String,
    val confidence: Float,
    val fullFrame: CapturedCameraFrame? = null,
)
