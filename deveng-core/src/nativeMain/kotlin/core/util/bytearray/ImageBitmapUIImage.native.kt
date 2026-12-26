package core.util.bytearray

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreGraphics.CGColorRenderingIntent
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGDataProviderCreateWithCFData
import platform.CoreGraphics.CGDataProviderRelease
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageCreate
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.UIKit.UIImage

private const val BITS_PER_COMPONENT = 8
private const val BYTES_PER_PIXEL = 4
private const val BITS_PER_PIXEL = BITS_PER_COMPONENT * BYTES_PER_PIXEL

/**
 * Skia's own `Image.encodeToData` must not be used here: its parameters differ between Compose versions, so a call
 * compiled in this library stops an app that uses a newer Compose version with an `IrLinkageError`. UIKit
 * encodes the returned image instead.
 *
 * [alphaInfo] tells UIKit how to read the alpha value. The color values are premultiplied, so an image that skips the
 * alpha value shows its transparent parts over black.
 */
@OptIn(ExperimentalForeignApi::class)
internal fun ImageBitmap.toUIImage(alphaInfo: CGImageAlphaInfo): UIImage? {
    val bytesPerRow = width * BYTES_PER_PIXEL
    val pixelLayout = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB)
    val pixels = asSkiaBitmap().readPixels(pixelLayout, bytesPerRow) ?: return null

    val pixelData = pixels.usePinned { pinned ->
        CFDataCreate(kCFAllocatorDefault, pinned.addressOf(0).reinterpret(), pixels.size.convert())
    }

    val dataProvider = CGDataProviderCreateWithCFData(pixelData)
    val colorSpace = CGColorSpaceCreateWithName(kCGColorSpaceSRGB)
    val coreGraphicsImage = CGImageCreate(
        width = width.convert(),
        height = height.convert(),
        bitsPerComponent = BITS_PER_COMPONENT.convert(),
        bitsPerPixel = BITS_PER_PIXEL.convert(),
        bytesPerRow = bytesPerRow.convert(),
        space = colorSpace,
        bitmapInfo = alphaInfo.value,
        provider = dataProvider,
        decode = null,
        shouldInterpolate = false,
        intent = CGColorRenderingIntent.kCGRenderingIntentDefault,
    )

    try {
        return coreGraphicsImage?.let { image -> UIImage.imageWithCGImage(image) }
    } finally {
        CGImageRelease(coreGraphicsImage)
        CGColorSpaceRelease(colorSpace)
        CGDataProviderRelease(dataProvider)
        pixelData?.let { data -> CFRelease(data) }
    }
}
