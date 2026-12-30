package core.platerecognition.ocr.region

/** How far the plate is widened before OCR. Horizontal is the reading direction of the plate, however the phone is held. */
internal data class OcrBoundingBoxPadding(
    val horizontalRatio: Float = 0f,
    val verticalRatio: Float = 0f
)
