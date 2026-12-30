package core.platerecognition

import core.platerecognition.ocr.region.CapturedCameraFrame

/**
 * A plate that enough reads agree on.
 *
 * @param plate Text of the plate.
 * @param confidence Average OCR confidence of the reads that agree on [plate].
 * @param fullFrame Whole camera frame of the read with the highest confidence. It stays usable after the callback returns.
 */
data class PlateRecognitionResult(
    val plate: String,
    val confidence: Float,
    val fullFrame: CapturedCameraFrame? = null,
)
