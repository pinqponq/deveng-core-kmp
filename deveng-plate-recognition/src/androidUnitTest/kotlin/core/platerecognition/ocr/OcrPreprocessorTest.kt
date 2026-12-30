package core.platerecognition.ocr

import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.ocr.pipeline.OcrPreprocessor
import core.platerecognition.ocr.region.OcrBoundingBoxPadding
import core.platerecognition.ocr.region.SourceRegionReader
import java.nio.FloatBuffer
import kotlin.test.Test
import kotlin.test.assertEquals

class OcrPreprocessorTest {

    @Test
    fun resize_withTheSameSize_writesRawRgbValuesPixelByPixel() {
        val preprocessor = OcrPreprocessor(
            inputWidth = 2,
            inputHeight = 1,
        )

        try {
            val destination = FloatBuffer.allocate(2 * 1 * 3)
            preprocessor.resizeRgbLinearInto(
                sourcePixels = intArrayOf(
                    rgb(red = 255, green = 0, blue = 0),
                    rgb(red = 0, green = 0, blue = 255),
                ),
                sourceWidth = 2,
                sourceHeight = 1,
                destination = destination,
            )

            assertEquals(255f, destination.get(0))
            assertEquals(0f, destination.get(1))
            assertEquals(0f, destination.get(2))
            assertEquals(0f, destination.get(3))
            assertEquals(0f, destination.get(4))
            assertEquals(255f, destination.get(5))
        } finally {
            preprocessor.close()
        }
    }

    @Test
    fun resize_withOnePixel_fillsTheOutputWithItsColor() {
        val preprocessor = OcrPreprocessor(
            inputWidth = 2,
            inputHeight = 2,
        )

        try {
            val destination = FloatBuffer.allocate(2 * 2 * 3)
            preprocessor.resizeRgbLinearInto(
                sourcePixels = intArrayOf(rgb(red = 12, green = 34, blue = 56)),
                sourceWidth = 1,
                sourceHeight = 1,
                destination = destination,
            )

            repeat(4) { pixel ->
                val offset = pixel * 3
                assertEquals(12f, destination.get(offset))
                assertEquals(34f, destination.get(offset + 1))
                assertEquals(56f, destination.get(offset + 2))
            }
        } finally {
            preprocessor.close()
        }
    }

    @Test
    fun resize_withAWideInput_fillsTheWholeBuffer() {
        val preprocessor = OcrPreprocessor(
            inputWidth = 2,
            inputHeight = 1,
        )

        try {
            val destination = FloatBuffer.allocate(2 * 1 * 3)
            preprocessor.resizeRgbLinearInto(
                sourcePixels = intArrayOf(rgb(red = 12, green = 34, blue = 56)),
                sourceWidth = 1,
                sourceHeight = 1,
                destination = destination,
            )

            assertEquals(2 * 1 * 3, destination.capacity())
            assertEquals(12f, destination.get(0))
            assertEquals(34f, destination.get(1))
            assertEquals(56f, destination.get(2))
        } finally {
            preprocessor.close()
        }
    }

    @Test
    fun resize_betweenDifferentRows_blendsEachRowHorizontallyFirst() {
        val destination = FloatBuffer.allocate(4 * 4 * 3)

        OcrPreprocessor(inputWidth = 4, inputHeight = 4).use { preprocessor ->
            preprocessor.resizeRgbLinearInto(
                sourcePixels = intArrayOf(
                    rgb(red = 0, green = 0, blue = 0), rgb(red = 0, green = 0, blue = 0),
                    rgb(red = 0, green = 0, blue = 0), rgb(red = 160, green = 0, blue = 0),
                ),
                sourceWidth = 2,
                sourceHeight = 2,
                destination = destination,
            )
        }

        // The output pixel in row 2, column 1 lies at three quarters of the height and a quarter of the width.
        val redIndex = (2 * 4 + 1) * 3
        assertEquals(160f * 0.75f * 0.25f, destination.get(redIndex))
    }

    private fun rgb(red: Int, green: Int, blue: Int): Int =
        (red shl 16) or (green shl 8) or blue
}
