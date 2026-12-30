package core.platerecognition.ocr.region

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.nanodet.geometry.isSidewaysRotation
import core.platerecognition.nanodet.model.PlateBoundingBox
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Reads and orients only the mapped plate region of the camera frame from CameraX's RGBA plane. */
internal class SourceRegionReader {
    private var rgbPixels = IntArray(0)
    private var orientedRgbPixels = IntArray(0)

    fun read(
        frame: AndroidCameraFrame,
        boundingBox: PlateBoundingBox,
        padding: OcrBoundingBoxPadding = OcrBoundingBoxPadding()
    ): SourceRegion {
        val bounds = resolveBounds(
            boundingBox = boundingBox,
            frameWidth = frame.width,
            frameHeight = frame.height,
            rotationDegrees = frame.rotationDegrees,
            padding = padding,
        )

        val plane = frame.planes.single()
        val buffer = plane.buffer.duplicate()
        val startPosition = buffer.position()

        val sourceWidth = bounds.width
        val sourceHeight = bounds.height
        val pixelCount = sourceWidth * sourceHeight
        val destination = getPixelBuffer(pixelCount)
        var destinationIndex = 0

        for (y in bounds.top..bounds.bottom) {
            val rowStart = startPosition + y * plane.rowStride

            for (x in bounds.left..bounds.right) {
                val pixelStart = rowStart + x * plane.pixelStride
                val red = buffer.get(pixelStart).toInt() and 0xFF
                val green = buffer.get(pixelStart + 1).toInt() and 0xFF
                val blue = buffer.get(pixelStart + 2).toInt() and 0xFF
                destination[destinationIndex++] = (red shl 16) or (green shl 8) or blue
            }
        }

        return rotateRegionPixels(
            bounds = bounds,
            sourcePixels = destination,
            rotationDegrees = frame.rotationDegrees
        )
    }

    /** Releases cached pixel buffers to free memory when analysis stops. */
    fun releaseBuffers() {
        rgbPixels = IntArray(0)
        orientedRgbPixels = IntArray(0)
    }

    private fun getPixelBuffer(requiredSize: Int): IntArray {
        if (rgbPixels.size < requiredSize) {
            rgbPixels = IntArray(requiredSize)
        }

        return rgbPixels
    }

    private fun getOrientedPixelBuffer(requiredSize: Int): IntArray {
        if (orientedRgbPixels.size < requiredSize) {
            orientedRgbPixels = IntArray(requiredSize)
        }

        return orientedRgbPixels
    }

    private fun rotateRegionPixels(
        bounds: SourceRegionBounds,
        sourcePixels: IntArray,
        rotationDegrees: Int
    ): SourceRegion {
        val sourceWidth = bounds.width
        val sourceHeight = bounds.height

        if (rotationDegrees == 0) {
            return SourceRegion(
                bounds = bounds,
                pixels = sourcePixels,
                pixelWidth = sourceWidth,
                pixelHeight = sourceHeight
            )
        }

        val orientedWidth = if (isSidewaysRotation(rotationDegrees)) {
            sourceHeight
        } else {
            sourceWidth
        }

        val orientedHeight = if (isSidewaysRotation(rotationDegrees)) {
            sourceWidth
        } else {
            sourceHeight
        }

        val orientedPixels = getOrientedPixelBuffer(sourcePixels.size)

        for (sourceY in 0 until sourceHeight) {
            for (sourceX in 0 until sourceWidth) {
                val orientedIndex = when (rotationDegrees) {
                    90 -> sourceX * orientedWidth + (sourceHeight - 1 - sourceY)
                    180 -> (sourceHeight - 1 - sourceY) * orientedWidth + (sourceWidth - 1 - sourceX)
                    270 -> (sourceWidth - 1 - sourceX) * orientedWidth + sourceY
                    else -> error("Unsupported frame rotation: $rotationDegrees")
                }

                orientedPixels[orientedIndex] = sourcePixels[sourceY * sourceWidth + sourceX]
            }
        }

        return SourceRegion(
            bounds = bounds,
            pixels = orientedPixels,
            pixelWidth = orientedWidth,
            pixelHeight = orientedHeight
        )
    }

    private fun resolveBounds(
        boundingBox: PlateBoundingBox,
        frameWidth: Int,
        frameHeight: Int,
        rotationDegrees: Int,
        padding: OcrBoundingBoxPadding,
    ): SourceRegionBounds {
        val left = min(boundingBox.left, boundingBox.right)
        val right = max(boundingBox.left, boundingBox.right)
        val top = min(boundingBox.top, boundingBox.bottom)
        val bottom = max(boundingBox.top, boundingBox.bottom)

        val isSideways = isSidewaysRotation(rotationDegrees)
        val xRatio = if (isSideways) padding.verticalRatio else padding.horizontalRatio
        val yRatio = if (isSideways) padding.horizontalRatio else padding.verticalRatio
        val xPadding = (right - left + 1f) * xRatio
        val yPadding = (bottom - top + 1f) * yRatio
        val maxX = (frameWidth - 1).toFloat()
        val maxY = (frameHeight - 1).toFloat()

        val paddedLeft = floor(left - xPadding).coerceIn(0f, maxX).toInt()
        val paddedTop = floor(top - yPadding).coerceIn(0f, maxY).toInt()
        val paddedRight = ceil(right + xPadding).coerceIn(0f, maxX).toInt()
        val paddedBottom = ceil(bottom + yPadding).coerceIn(0f, maxY).toInt()

        return SourceRegionBounds(
            left = paddedLeft,
            top = paddedTop,
            right = paddedRight,
            bottom = paddedBottom
        )
    }
}
