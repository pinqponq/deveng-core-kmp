package core.util.bytearray

import androidx.compose.ui.graphics.toPixelMap
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.Color
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ImageSizeProcessorWasmJsTest {

    private val imageSizeProcessor = ImageSizeProcessor()

    @Test
    fun resizeAndCompressBytes_withImageLargerThanTheTarget_returnsSmallerJpegWithTheSameColors() = runTest {
        val resizedBytes = imageSizeProcessor.resizeAndCompressBytes(createPng(), TARGET_SIDE, HIGH_QUALITY)

        assertContentEquals(JPEG_SIGNATURE, resizedBytes.copyOf(JPEG_SIGNATURE.size))
        val image = resizedBytes.toImageBitmap()
        assertEquals(TARGET_SIDE to TARGET_SIDE / 2, image.width to image.height)
        val pixels = image.toPixelMap()
        assertSimilarColor(LEFT_COLOR, pixels[TARGET_SIDE / 8, TARGET_SIDE / 4])
        assertSimilarColor(RIGHT_COLOR, pixels[TARGET_SIDE * 7 / 8, TARGET_SIDE / 4])
    }

    @Test
    fun resizeAndCompressBytes_withImageSmallerThanTheTarget_keepsTheSize() = runTest {
        val compressedBytes = imageSizeProcessor.resizeAndCompressBytes(createPng(), IMAGE_WIDTH * 2, HIGH_QUALITY)

        assertContentEquals(JPEG_SIGNATURE, compressedBytes.copyOf(JPEG_SIGNATURE.size))
        val image = compressedBytes.toImageBitmap()
        assertEquals(IMAGE_WIDTH to IMAGE_HEIGHT, image.width to image.height)
    }

    @Test
    fun resizeAndCompressBytes_withLowerQuality_returnsFewerBytes() = runTest {
        val png = createPng()

        val highQualityBytes = imageSizeProcessor.resizeAndCompressBytes(png, IMAGE_WIDTH, HIGH_QUALITY)
        val lowQualityBytes = imageSizeProcessor.resizeAndCompressBytes(png, IMAGE_WIDTH, LOW_QUALITY)

        assertTrue(lowQualityBytes.size < highQualityBytes.size)
    }

    @Test
    fun resizeAndCompressBytes_withQualityOutsideTheRange_usesTheNearestAllowedQuality() = runTest {
        val png = createPng()

        assertContentEquals(
            imageSizeProcessor.resizeAndCompressBytes(png, IMAGE_WIDTH, quality = 100),
            imageSizeProcessor.resizeAndCompressBytes(png, IMAGE_WIDTH, quality = 250),
        )
        assertContentEquals(
            imageSizeProcessor.resizeAndCompressBytes(png, IMAGE_WIDTH, quality = 1),
            imageSizeProcessor.resizeAndCompressBytes(png, IMAGE_WIDTH, quality = -5),
        )
    }

    @Test
    fun resizeAndCompressBytes_withHalfTransparentColor_blendsTheColorWithBlack() = runTest {
        val png = createPng(leftColor = Color.withA(LEFT_COLOR, HALF_ALPHA))

        val pixels = imageSizeProcessor.resizeAndCompressBytes(png, IMAGE_WIDTH, HIGH_QUALITY)
            .toImageBitmap()
            .toPixelMap()

        val blendedColor = Color.makeRGB(
            Color.getR(LEFT_COLOR) * HALF_ALPHA / MAX_CHANNEL_VALUE,
            Color.getG(LEFT_COLOR) * HALF_ALPHA / MAX_CHANNEL_VALUE,
            Color.getB(LEFT_COLOR) * HALF_ALPHA / MAX_CHANNEL_VALUE,
        )
        assertSimilarColor(blendedColor, pixels[IMAGE_WIDTH / 8, IMAGE_HEIGHT / 2])
    }

    private fun createPng(leftColor: Int = LEFT_COLOR): ByteArray {
        val surface = Surface.makeRasterN32Premul(IMAGE_WIDTH, IMAGE_HEIGHT)
        surface.canvas.clear(leftColor)
        surface.canvas.drawRect(
            Rect.makeXYWH(IMAGE_WIDTH / 2f, 0f, IMAGE_WIDTH / 2f, IMAGE_HEIGHT.toFloat()),
            Paint().apply { color = RIGHT_COLOR },
        )
        val image: Image = surface.makeImageSnapshot()
        return assertNotNull(image.encodeToData()).bytes
    }

    private fun assertSimilarColor(expected: Int, actual: androidx.compose.ui.graphics.Color) {
        val largestDifference = maxOf(
            abs(Color.getR(expected) - actual.red * MAX_CHANNEL_VALUE),
            abs(Color.getG(expected) - actual.green * MAX_CHANNEL_VALUE),
            abs(Color.getB(expected) - actual.blue * MAX_CHANNEL_VALUE),
        )

        assertTrue(largestDifference < JPEG_COLOR_TOLERANCE, "largest color difference was $largestDifference")
    }

    private companion object {
        const val IMAGE_WIDTH = 256
        const val IMAGE_HEIGHT = 128
        const val TARGET_SIDE = 64
        const val HIGH_QUALITY = 95
        const val LOW_QUALITY = 10
        const val MAX_CHANNEL_VALUE = 255
        const val HALF_ALPHA = 128
        const val JPEG_COLOR_TOLERANCE = 12
        val LEFT_COLOR = Color.makeRGB(200, 60, 20)
        val RIGHT_COLOR = Color.makeRGB(20, 90, 180)
        val JPEG_SIGNATURE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    }
}
