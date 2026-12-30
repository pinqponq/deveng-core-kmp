package core.platerecognition.nanodet.geometry

import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.nanodet.model.PlateDetectionResult
import kotlin.math.max
import kotlin.math.min

/** Converts a bounding box from the coordinates of the detector input to those of the camera frame. */
internal object FrameCoordinateMapper {

    fun map(
        detection: PlateDetectionResult,
        transform: FrameTransform,
    ): PlateDetectionResult {
        return PlateDetectionResult(
            boundingBox = mapBoundingBox(detection.boundingBox, transform),
            confidence = detection.confidence
        )
    }

    private fun mapBoundingBox(
        boundingBox: PlateBoundingBox,
        transform: FrameTransform,
    ): PlateBoundingBox {
        val detectorBox = normalizeAndClamp(
            left = boundingBox.left,
            top = boundingBox.top,
            right = boundingBox.right,
            bottom = boundingBox.bottom,
            maxX = (transform.inputWidth - 1).toFloat(),
            maxY = (transform.inputHeight - 1).toFloat()
        )

        val rotatedBox = normalizeAndClamp(
            left = (detectorBox.left - transform.paddingX) / transform.scaleX,
            top = (detectorBox.top - transform.paddingY) / transform.scaleY,
            right = (detectorBox.right - transform.paddingX) / transform.scaleX,
            bottom = (detectorBox.bottom - transform.paddingY) / transform.scaleY,
            maxX = (transform.rotatedWidth - 1).toFloat(),
            maxY = (transform.rotatedHeight - 1).toFloat()
        )

        return when (transform.rotationDegrees) {
            0 -> sourceBox(
                left = rotatedBox.left,
                top = rotatedBox.top,
                right = rotatedBox.right,
                bottom = rotatedBox.bottom,
                transform = transform
            )

            90 -> sourceBox(
                left = rotatedBox.top,
                top = (transform.sourceHeight - 1).toFloat() - rotatedBox.right,
                right = rotatedBox.bottom,
                bottom = (transform.sourceHeight - 1).toFloat() - rotatedBox.left,
                transform = transform
            )

            180 -> sourceBox(
                left = (transform.sourceWidth - 1).toFloat() - rotatedBox.right,
                top = (transform.sourceHeight - 1).toFloat() - rotatedBox.bottom,
                right = (transform.sourceWidth - 1).toFloat() - rotatedBox.left,
                bottom = (transform.sourceHeight - 1).toFloat() - rotatedBox.top,
                transform = transform
            )

            270 -> sourceBox(
                left = (transform.sourceWidth - 1).toFloat() - rotatedBox.bottom,
                top = rotatedBox.left,
                right = (transform.sourceWidth - 1).toFloat() - rotatedBox.top,
                bottom = rotatedBox.right,
                transform = transform
            )
            else -> error("Unsupported frame rotation: ${transform.rotationDegrees}")
        }
    }

    private fun sourceBox(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        transform: FrameTransform
    ): PlateBoundingBox {
        val normalized = normalizeAndClamp(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            maxX = (transform.sourceWidth - 1).toFloat(),
            maxY = (transform.sourceHeight - 1).toFloat()
        )

        return PlateBoundingBox(
            left = normalized.left,
            top = normalized.top,
            right = normalized.right,
            bottom = normalized.bottom
        )
    }

    private fun normalizeAndClamp(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        maxX: Float,
        maxY: Float
    ): PlateBoundingBox {
        val normalizedLeft = min(left, right).coerceIn(0f, maxX)
        val normalizedRight = max(left, right).coerceIn(0f, maxX)
        val normalizedTop = min(top, bottom).coerceIn(0f, maxY)
        val normalizedBottom = max(top, bottom).coerceIn(0f, maxY)
        return PlateBoundingBox(
            left = min(normalizedLeft, normalizedRight),
            top = min(normalizedTop, normalizedBottom),
            right = max(normalizedLeft, normalizedRight),
            bottom = max(normalizedTop, normalizedBottom)
        )
    }
}
