package core.platerecognition

import core.platerecognition.manager.ModelSessionReleasePolicy
import core.platerecognition.nanodet.NanoDetConfig
import core.platerecognition.ocr.FastPlateOcrConfig

/**
 * Settings of plate recognition.
 *
 * A plate is reported when [validationWindowSize] valid reads were made and [requiredMatchingReads] of the last
 * [validationWindowSize] have the same text. Matching reads are not reported before the window is full. A read is valid when its confidence reaches the threshold of [ocrConfig]. Every read in the window
 * keeps a copy of its whole camera frame, so a large window needs much memory.
 *
 * Width, height and padding belong to the plate as it is read, however the phone is held.
 */
data class PlateRecognitionConfig(
    val detectorConfig: NanoDetConfig = NanoDetConfig(),
    val ocrConfig: FastPlateOcrConfig = FastPlateOcrConfig(),
    val minimumBoundingBoxWidthPx: Float = 32f,
    val minimumBoundingBoxHeightPx: Float = 8f,
    val boundingBoxPaddingHorizontalRatio: Float = 0f,
    val boundingBoxPaddingVerticalRatio: Float = 0f,
    val requiredMatchingReads: Int = 2,
    val validationWindowSize: Int = 3,
    val lockAfterSuccessfulRead: Boolean = true,
    val modelSessionReleasePolicy: ModelSessionReleasePolicy = ModelSessionReleasePolicy.MANUAL,
) {
    init {
        require(isFiniteAndNotNegative(minimumBoundingBoxWidthPx) && isFiniteAndNotNegative(minimumBoundingBoxHeightPx)) {
            "The minimum bounding box size must be finite and cannot be negative."
        }

        require(isFiniteAndNotNegative(boundingBoxPaddingHorizontalRatio) && isFiniteAndNotNegative(boundingBoxPaddingVerticalRatio)) {
            "The bounding box padding must be finite and cannot be negative."
        }

        require(requiredMatchingReads in 1..validationWindowSize) {
            "requiredMatchingReads must be between 1 and validationWindowSize."
        }

        require(lockAfterSuccessfulRead || modelSessionReleasePolicy != ModelSessionReleasePolicy.AFTER_SUCCESS) {
            "Automatic session release requires lockAfterSuccessfulRead = true."
        }
    }
}

private fun isFiniteAndNotNegative(value: Float): Boolean = value.isFinite() && value >= 0f
