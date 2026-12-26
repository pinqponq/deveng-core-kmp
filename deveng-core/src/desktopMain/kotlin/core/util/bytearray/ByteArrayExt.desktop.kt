package core.util.bytearray

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO

private const val PNG_FORMAT_NAME = "png"

actual fun ByteArray.toImageBitmap(): ImageBitmap {
    val skiaImage = Image.makeFromEncoded(this)
    return skiaImage.toComposeImageBitmap()
}

actual fun ImageBitmap.toByteArray(): ByteArray? {
    val image = toBufferedImage(BufferedImage.TYPE_INT_ARGB, ColorAlphaType.UNPREMUL) ?: return null
    val outputStream = ByteArrayOutputStream()
    val isEncoded = ImageIO.write(image, PNG_FORMAT_NAME, outputStream)
    return outputStream.toByteArray().takeIf { isEncoded }
}

actual fun ImageBitmap.toVideoThumbnailByteArray(): ByteArray? {
    // Premultiplied colors over black are the pixels themselves, so the JPEG only drops the alpha value.
    val image = toBufferedImage(BufferedImage.TYPE_INT_RGB, ColorAlphaType.PREMUL) ?: return null
    return image.toJpegByteArray(VIDEO_THUMBNAIL_JPEG_QUALITY)
}

/**
 * Copies the pixels into a [BufferedImage], so that ImageIO can encode them.
 *
 * Skia's `Image.encodeToData` and Compose's `toAwtImage` must not be used here: both differ between Compose
 * versions, so a call compiled in this library fails in an app that uses a newer Compose version.
 */
private fun ImageBitmap.toBufferedImage(imageType: Int, alphaType: ColorAlphaType): BufferedImage? {
    val pixelLayout = ImageInfo(width, height, ColorType.BGRA_8888, alphaType, ColorSpace.sRGB)
    val pixelBytes = asSkiaBitmap().readPixels(pixelLayout, width * Int.SIZE_BYTES) ?: return null
    val pixels = IntArray(width * height)
    ByteBuffer.wrap(pixelBytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(pixels)

    return BufferedImage(width, height, imageType).apply {
        raster.setDataElements(0, 0, width, height, pixels)
    }
}
