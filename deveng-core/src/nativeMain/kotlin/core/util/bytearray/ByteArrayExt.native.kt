package core.util.bytearray

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import core.domain.camera.utils.toByteArray
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGImageAlphaInfo
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePNGRepresentation

private const val MAX_QUALITY_PERCENT = 100.0

actual fun ByteArray.toImageBitmap(): ImageBitmap {
    val skiaImage = Image.makeFromEncoded(this)
    return skiaImage.toComposeImageBitmap()
}

actual fun ImageBitmap.toByteArray(): ByteArray? {
    val image = toUIImage(CGImageAlphaInfo.kCGImageAlphaPremultipliedLast) ?: return null
    return UIImagePNGRepresentation(image)?.toByteArray()
}

actual fun ImageBitmap.toVideoThumbnailByteArray(): ByteArray? {
    val image = toUIImage(CGImageAlphaInfo.kCGImageAlphaNoneSkipLast) ?: return null
    return UIImageJPEGRepresentation(image, VIDEO_THUMBNAIL_JPEG_QUALITY / MAX_QUALITY_PERCENT)?.toByteArray()
}
