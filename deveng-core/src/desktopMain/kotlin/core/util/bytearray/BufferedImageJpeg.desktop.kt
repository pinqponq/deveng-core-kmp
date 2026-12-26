package core.util.bytearray

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.ImageWriter

private const val JPEG_FORMAT_NAME = "jpg"
private const val MAX_QUALITY_PERCENT = 100

/** The image must have no alpha channel: ImageIO writes no JPEG for an image that has one. */
internal fun BufferedImage.toJpegByteArray(quality: Int): ByteArray? {
    val writers = ImageIO.getImageWritersByFormatName(JPEG_FORMAT_NAME)
    if (!writers.hasNext()) return null

    val writer: ImageWriter = writers.next()
    val writeParam: ImageWriteParam = writer.defaultWriteParam.apply {
        if (canWriteCompressed()) {
            compressionMode = ImageWriteParam.MODE_EXPLICIT
            compressionQuality = quality.coerceIn(1, MAX_QUALITY_PERCENT) / MAX_QUALITY_PERCENT.toFloat()
        }
    }

    val outputStream = ByteArrayOutputStream()
    ImageIO.createImageOutputStream(outputStream).use { imageOutputStream ->
        writer.output = imageOutputStream
        writer.write(null, IIOImage(this, null, null), writeParam)
        writer.dispose()
    }

    return outputStream.toByteArray()
}
