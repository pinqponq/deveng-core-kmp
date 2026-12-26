@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package core.util.bytearray

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val BYTES_PER_PIXEL = 4
private const val MAX_QUALITY_PERCENT = 100.0
private const val JPEG_DATA_URL_PREFIX = "data:image/jpeg;base64,"

/**
 * [quality] is a value in 1..100. Returns null when the image cannot be decoded.
 *
 * Skia's own `Image.encodeToData` must not be used here: its parameters differ between Compose versions, so a call
 * compiled in this library fails with an `IrLinkageError` in an app that uses a newer Compose version.
 */
@OptIn(ExperimentalEncodingApi::class)
internal fun Image.toJpegByteArray(quality: Int): ByteArray? {
    val pixelLayout = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL, ColorSpace.sRGB)
    val bitmap = Bitmap()
    val isDecoded = bitmap.allocPixels(pixelLayout.withColorAlphaType(ColorAlphaType.PREMUL)) && readPixels(bitmap)
    if (!isDecoded) return null

    val pixels = bitmap.readPixels(pixelLayout, width * BYTES_PER_PIXEL) ?: return null
    val dataUrl = encodeRgbaPixelsAsJpegDataUrl(Base64.encode(pixels), width, height, quality / MAX_QUALITY_PERCENT)
    if (!dataUrl.startsWith(JPEG_DATA_URL_PREFIX)) return null

    return Base64.decode(dataUrl, startIndex = JPEG_DATA_URL_PREFIX.length)
}

@JsFun(
    """(base64Pixels, width, height, quality) => {
    const binary = atob(base64Pixels);
    const pixels = new Uint8ClampedArray(binary.length);
    for (let index = 0; index < binary.length; index++) pixels[index] = binary.charCodeAt(index);
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    canvas.getContext('2d').putImageData(new ImageData(pixels, width, height), 0, 0);
    return canvas.toDataURL('image/jpeg', quality);
}""",
)
private external fun encodeRgbaPixelsAsJpegDataUrl(
    base64Pixels: String,
    width: Int,
    height: Int,
    quality: Double,
): String
