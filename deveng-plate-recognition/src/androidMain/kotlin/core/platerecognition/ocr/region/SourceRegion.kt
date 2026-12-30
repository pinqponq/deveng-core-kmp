package core.platerecognition.ocr.region

/** Packed RGB pixels copied from the CameraX source frame and oriented for OCR. */
internal data class SourceRegion(
    val bounds: SourceRegionBounds,
    val pixels: IntArray,
    val pixelWidth: Int = bounds.width,
    val pixelHeight: Int = bounds.height
)
