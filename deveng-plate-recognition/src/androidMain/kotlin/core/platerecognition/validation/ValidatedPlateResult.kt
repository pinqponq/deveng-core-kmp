package core.platerecognition.validation

import core.platerecognition.ocr.region.CapturedCameraFrame

/**
 * Represents a valid plate read stored in the rolling validation window.
 */
internal data class ValidatedPlateResult(
    val text: String,
    val confidence: Float,
    val fullFrame: CapturedCameraFrame?
)
