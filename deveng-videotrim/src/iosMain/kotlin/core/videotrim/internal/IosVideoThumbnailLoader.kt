@file:OptIn(ExperimentalForeignApi::class)

package core.videotrim.internal

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import core.util.CustomLogger
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAsset
import platform.AVFoundation.AVAssetImageGenerator
import platform.AVFoundation.AVAssetImageGeneratorSucceeded
import platform.AVFoundation.valueWithCMTime
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.Foundation.NSValue
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

private const val BYTES_PER_PIXEL = 4
private const val BITS_PER_COLOR = 8

// Room for a wide picture. The generator keeps the shape of the video inside this box.
private const val MAX_ASPECT_RATIO = 3

internal class IosVideoThumbnailLoader(asset: AVAsset, heightPixels: Int) : VideoThumbnailLoader {
    private val generator = AVAssetImageGenerator(asset = asset).apply {
        appliesPreferredTrackTransform = true
        maximumSize = CGSizeMake((heightPixels * MAX_ASPECT_RATIO).toDouble(), (heightPixels * MAX_ASPECT_RATIO).toDouble())
    }

    override suspend fun load(timeMillis: Long): ImageBitmap? = suspendCancellableCoroutine { continuation ->
        val time = NSValue.valueWithCMTime(timeMillis.toMediaTime())
        generator.generateCGImagesAsynchronouslyForTimes(listOf(time)) { _, image, _, result, error ->
            val bitmap = if (result == AVAssetImageGeneratorSucceeded) image?.toImageBitmap() else null
            if (error != null) CustomLogger.log("No thumbnail at $timeMillis ms: $error")
            if (continuation.isActive) continuation.resume(bitmap)
        }
        continuation.invokeOnCancellation { generator.cancelAllCGImageGeneration() }
    }

    override fun release() = generator.cancelAllCGImageGeneration()
}

private fun CGImageRef.toImageBitmap(): ImageBitmap {
    val width = CGImageGetWidth(this).toInt()
    val height = CGImageGetHeight(this).toInt()
    val bytesPerRow = width * BYTES_PER_PIXEL
    val pixels = ByteArray(bytesPerRow * height)
    pixels.usePinned { pinnedPixels ->
        val colorSpace = CGColorSpaceCreateWithName(kCGColorSpaceSRGB)
        val context = CGBitmapContextCreate(
            data = pinnedPixels.addressOf(0),
            width = width.toULong(),
            height = height.toULong(),
            bitsPerComponent = BITS_PER_COLOR.toULong(),
            bytesPerRow = bytesPerRow.toULong(),
            space = colorSpace,
            bitmapInfo = CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value,
        )
        CGContextDrawImage(context, CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()), this)
        CGContextRelease(context)
        CGColorSpaceRelease(colorSpace)
    }
    val imageInfo = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB)

    return Image.makeRaster(imageInfo, pixels, bytesPerRow).toComposeImageBitmap()
}
