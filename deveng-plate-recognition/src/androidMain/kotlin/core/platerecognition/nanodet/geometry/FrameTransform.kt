package core.platerecognition.nanodet.geometry

/**
 * Geometry applied between the source camera frame and the detector input.
 *
 * [scaleX] and [scaleY] convert coordinates from the rotated source image to
 * detector coordinates. Padding values are expressed in detector coordinates.
 */
internal data class FrameTransform(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val rotatedWidth: Int,
    val rotatedHeight: Int,
    val inputWidth: Int,
    val inputHeight: Int,
    val scaleX: Float,
    val scaleY: Float,
    val paddingX: Float = 0f,
    val paddingY: Float = 0f,
    val rotationDegrees: Int
) {
    companion object {
        /** Creates the transform used by the current direct, non-letterboxed resize paths. */
        fun directResize(
            sourceWidth: Int,
            sourceHeight: Int,
            inputWidth: Int,
            inputHeight: Int,
            rotationDegrees: Int
        ): FrameTransform {
            val rotatedWidth = if (isSidewaysRotation(rotationDegrees)) {
                sourceHeight
            } else {
                sourceWidth
            }

            val rotatedHeight = if (isSidewaysRotation(rotationDegrees)) {
                sourceWidth
            } else {
                sourceHeight
            }

            return FrameTransform(
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                rotatedWidth = rotatedWidth,
                rotatedHeight = rotatedHeight,
                inputWidth = inputWidth,
                inputHeight = inputHeight,
                scaleX = inputWidth.toFloat() / rotatedWidth,
                scaleY = inputHeight.toFloat() / rotatedHeight,
                rotationDegrees = rotationDegrees
            )
        }
    }
}

/** True when width and height of the camera frame are swapped on the screen. */
internal fun isSidewaysRotation(rotationDegrees: Int): Boolean = rotationDegrees == 90 || rotationDegrees == 270
