package core.platerecognition.validation

import core.platerecognition.nanodet.geometry.isSidewaysRotation
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.nanodet.model.PlateDetectionResult

/** Filters mapped detector results before any OCR inference is started. */
internal class PlateQualityGate(
    private val detectionConfidenceThreshold: Float,
    private val minimumBoundingBoxWidthPx: Float,
    private val minimumBoundingBoxHeightPx: Float
) {
    fun selectAcceptableDetection(
        detection: PlateDetectionResult?,
        frameWidth: Int,
        frameHeight: Int,
        rotationDegrees: Int,
    ): PlateDetectionResult? {
        if (detection == null || frameWidth <= 0 || frameHeight <= 0) return null
        return if (isAcceptable(detection, frameWidth, frameHeight, rotationDegrees)) detection else null
    }

    private fun isAcceptable(
        detection: PlateDetectionResult,
        frameWidth: Int,
        frameHeight: Int,
        rotationDegrees: Int,
    ): Boolean {
        val boundingBox = detection.boundingBox

        if (!isConfidenceValid(detection.confidence) || !isBoundingBoxValid(boundingBox, frameWidth, frameHeight)) {
            return false
        }

        return isBoxSizeValid(boundingBox, rotationDegrees)
    }

    /** The box lies in the camera frame, where a plate stands upright when the phone is held in portrait. */
    private fun isBoxSizeValid(box: PlateBoundingBox, rotationDegrees: Int): Boolean {
        val frameBoxWidth = box.right - box.left + 1f
        val frameBoxHeight = box.bottom - box.top + 1f
        val isSideways = isSidewaysRotation(rotationDegrees)
        val plateWidth = if (isSideways) frameBoxHeight else frameBoxWidth
        val plateHeight = if (isSideways) frameBoxWidth else frameBoxHeight
        return plateWidth >= minimumBoundingBoxWidthPx && plateHeight >= minimumBoundingBoxHeightPx
    }

    private fun isConfidenceValid(confidence: Float): Boolean {
        return confidence.isFinite() && confidence >= detectionConfidenceThreshold
    }

    private fun isBoundingBoxValid(
        box: PlateBoundingBox,
        frameWidth: Int,
        frameHeight: Int
    ): Boolean {
        val isBoxValid = box.left.isFinite() &&
            box.top.isFinite() &&
            box.right.isFinite() &&
            box.bottom.isFinite() &&
            box.left <= box.right &&
            box.top <= box.bottom

        if (!isBoxValid) return false

        val maxX = (frameWidth - 1).toFloat()
        val maxY = (frameHeight - 1).toFloat()

        return box.left >= 0f &&
            box.top >= 0f &&
            box.right <= maxX &&
            box.bottom <= maxY
    }
}
