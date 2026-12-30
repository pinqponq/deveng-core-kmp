package core.platerecognition.ocr.pipeline

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.ocr.region.OcrBoundingBoxPadding
import core.platerecognition.ocr.region.SourceRegionReader
import java.nio.FloatBuffer
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/** Converts a plate region of the camera frame into fast-plate-ocr v5's raw RGB float32 tensor. */
internal class OcrPreprocessor(
    private val inputWidth: Int,
    private val inputHeight: Int,
    private val regionReader: SourceRegionReader = SourceRegionReader()
) : AutoCloseable {

    fun preprocessInto(
        frame: AndroidCameraFrame,
        boundingBox: PlateBoundingBox,
        destination: FloatBuffer,
        padding: OcrBoundingBoxPadding = OcrBoundingBoxPadding()
    ) {
        val region = regionReader.read(frame, boundingBox, padding)

        resizeRgbLinearInto(
            sourcePixels = region.pixels,
            sourceWidth = region.pixelWidth,
            sourceHeight = region.pixelHeight,
            destination = destination
        )
    }

    /** Releases cached pixel buffers held by the region reader to free memory. */
    override fun close() {
        regionReader.releaseBuffers()
    }

    internal fun resizeRgbLinearInto(
        sourcePixels: IntArray,
        sourceWidth: Int,
        sourceHeight: Int,
        destination: FloatBuffer
    ) {
        destination.clear()

        for (destinationY in 0 until inputHeight) {
            val sourceY = ((destinationY + 0.5f) * sourceHeight / inputHeight - 0.5f)
                .coerceIn(0f, (sourceHeight - 1).toFloat())
            val top = floor(sourceY).toInt()
            val bottom = min(top + 1, sourceHeight - 1)
            val yFraction = sourceY - top

            val topRow = top * sourceWidth
            val bottomRow = bottom * sourceWidth

            for (destinationX in 0 until inputWidth) {
                val sourceX = ((destinationX + 0.5f) * sourceWidth / inputWidth - 0.5f)
                    .coerceIn(0f, (sourceWidth - 1).toFloat())
                val left = floor(sourceX).toInt()
                val right = min(left + 1, sourceWidth - 1)
                val xFraction = sourceX - left

                val topLeft = sourcePixels[topRow + left]
                val topRight = sourcePixels[topRow + right]
                val bottomLeft = sourcePixels[bottomRow + left]
                val bottomRight = sourcePixels[bottomRow + right]

                destination.put(interpolateChannel(topLeft, topRight, bottomLeft, bottomRight, shift = 16, xFraction, yFraction))
                destination.put(interpolateChannel(topLeft, topRight, bottomLeft, bottomRight, shift = 8, xFraction, yFraction))
                destination.put(interpolateChannel(topLeft, topRight, bottomLeft, bottomRight, shift = 0, xFraction, yFraction))
            }
        }

        destination.rewind()
    }

    private fun interpolateChannel(
        topLeft: Int,
        topRight: Int,
        bottomLeft: Int,
        bottomRight: Int,
        shift: Int,
        xFraction: Float,
        yFraction: Float
    ): Float {
        val topLeftChannel = (topLeft ushr shift) and 0xFF
        val topRightChannel = (topRight ushr shift) and 0xFF
        val bottomLeftChannel = (bottomLeft ushr shift) and 0xFF
        val bottomRightChannel = (bottomRight ushr shift) and 0xFF

        val top = topLeftChannel + (topRightChannel - topLeftChannel) * xFraction
        val bottom = bottomLeftChannel + (bottomRightChannel - bottomLeftChannel) * xFraction
        return (top + (bottom - top) * yFraction)
            .roundToInt()
            .coerceIn(0, 255)
            .toFloat()
    }
}
