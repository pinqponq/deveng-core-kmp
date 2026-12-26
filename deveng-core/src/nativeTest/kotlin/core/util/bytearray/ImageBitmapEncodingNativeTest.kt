package core.util.bytearray

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toPixelMap
import core.domain.camera.utils.toByteArray as toCameraByteArray
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ImageBitmapEncodingNativeTest {

    @Test
    fun toByteArray_withTransparentAndOpaquePixels_returnsPngWithTheSamePixels() {
        val image = createHalfTransparentImage()

        val encodedBytes = assertNotNull(image.toByteArray())

        assertContentEquals(PNG_SIGNATURE, encodedBytes.copyOf(PNG_SIGNATURE.size))
        val decodedImage = encodedBytes.toImageBitmap()
        assertEquals(IMAGE_WIDTH to IMAGE_HEIGHT, decodedImage.width to decodedImage.height)
        val pixels = decodedImage.toPixelMap()
        assertEquals(LEFT_COLOR, pixels[LEFT_X, MIDDLE_Y])
        assertEquals(0f, pixels[RIGHT_X, MIDDLE_Y].alpha)
    }

    @Test
    fun cameraToByteArray_withTransparentAndOpaquePixels_returnsTheSamePngAsToByteArray() {
        val image = createHalfTransparentImage()

        assertContentEquals(image.toByteArray(), image.toCameraByteArray())
    }

    @Test
    fun toByteArray_withHalfTransparentColor_keepsColorAndAlpha() {
        val image = createImageWithHalfTransparentLeftSide()

        val pixels = assertNotNull(image.toByteArray()).toImageBitmap().toPixelMap()

        assertEquals(HALF_ALPHA, pixels[LEFT_X, MIDDLE_Y].alpha, ALPHA_TOLERANCE)
        assertSimilarColor(LEFT_COLOR, pixels[LEFT_X, MIDDLE_Y])
    }

    @Test
    fun toVideoThumbnailByteArray_withTwoColors_returnsJpegWithTheSameSizeAndColors() {
        val image = createTwoColorImage()

        val encodedBytes = assertNotNull(image.toVideoThumbnailByteArray())

        assertContentEquals(JPEG_SIGNATURE, encodedBytes.copyOf(JPEG_SIGNATURE.size))
        val decodedImage = encodedBytes.toImageBitmap()
        assertEquals(IMAGE_WIDTH to IMAGE_HEIGHT, decodedImage.width to decodedImage.height)
        val pixels = decodedImage.toPixelMap()
        assertSimilarColor(LEFT_COLOR, pixels[LEFT_X, MIDDLE_Y])
        assertSimilarColor(RIGHT_COLOR, pixels[RIGHT_X, MIDDLE_Y])
    }

    @Test
    fun toVideoThumbnailByteArray_withHalfTransparentColor_blendsTheColorWithBlack() {
        val image = createImageWithHalfTransparentLeftSide()

        val pixels = assertNotNull(image.toVideoThumbnailByteArray()).toImageBitmap().toPixelMap()

        val blendedColor = Color(
            red = LEFT_COLOR.red * HALF_ALPHA,
            green = LEFT_COLOR.green * HALF_ALPHA,
            blue = LEFT_COLOR.blue * HALF_ALPHA,
        )
        assertSimilarColor(blendedColor, pixels[LEFT_X, MIDDLE_Y])
    }

    private fun createImageWithHalfTransparentLeftSide() = ImageBitmap(IMAGE_WIDTH, IMAGE_HEIGHT).also { image ->
        Canvas(image).drawRect(LEFT_HALF, Paint().apply { color = LEFT_COLOR.copy(alpha = HALF_ALPHA) })
    }

    private fun createTwoColorImage(): ImageBitmap = createHalfTransparentImage().also { image ->
        Canvas(image).drawRect(RIGHT_HALF, Paint().apply { color = RIGHT_COLOR })
    }

    private fun createHalfTransparentImage(): ImageBitmap = ImageBitmap(IMAGE_WIDTH, IMAGE_HEIGHT).also { image ->
        Canvas(image).drawRect(LEFT_HALF, Paint().apply { color = LEFT_COLOR })
    }

    private fun assertSimilarColor(expected: Color, actual: Color) {
        val largestDifference = maxOf(
            abs(expected.red - actual.red),
            abs(expected.green - actual.green),
            abs(expected.blue - actual.blue),
        )

        assertTrue(largestDifference < JPEG_COLOR_TOLERANCE, "expected $expected but was $actual")
    }

    private companion object {
        const val IMAGE_WIDTH = 64
        const val IMAGE_HEIGHT = 32
        const val LEFT_X = 8
        const val RIGHT_X = 56
        const val MIDDLE_Y = 16
        const val JPEG_COLOR_TOLERANCE = 0.05f
        const val HALF_ALPHA = 0.5f
        const val ALPHA_TOLERANCE = 0.01f
        val LEFT_COLOR = Color(red = 200, green = 60, blue = 20)
        val RIGHT_COLOR = Color(red = 20, green = 90, blue = 180)
        val LEFT_HALF = Rect(0f, 0f, IMAGE_WIDTH / 2f, IMAGE_HEIGHT.toFloat())
        val RIGHT_HALF = Rect(IMAGE_WIDTH / 2f, 0f, IMAGE_WIDTH.toFloat(), IMAGE_HEIGHT.toFloat())
        val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val JPEG_SIGNATURE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    }
}
