package core.platerecognition.ocr.region

/** Integer pixel bounds used while reading a plate region of the camera frame. */
internal data class SourceRegionBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int
        get() = right - left + 1

    val height: Int
        get() = bottom - top + 1
}
