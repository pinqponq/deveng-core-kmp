@file:OptIn(ExperimentalForeignApi::class)

package core.videotrim.internal

import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.get
import kotlinx.cinterop.readValue
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.runBlocking
import platform.AVFoundation.AVAssetReader
import platform.AVFoundation.AVAssetReaderTrackOutput
import platform.AVFoundation.AVAssetTrack
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVVideoTransferFunction_ITU_R_709_2
import platform.AVFoundation.colorTransferFunction
import platform.AVFoundation.timeRange
import platform.AVFoundation.tracksWithMediaType
import platform.AVFoundation.videoComposition
import platform.CoreFoundation.CFRelease
import platform.CoreMedia.CMSampleBufferGetImageBuffer
import platform.CoreMedia.CMSampleBufferRef
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreVideo.CVPixelBufferGetBaseAddress
import platform.CoreVideo.CVPixelBufferGetBytesPerRow
import platform.CoreVideo.CVPixelBufferGetHeight
import platform.CoreVideo.CVPixelBufferGetWidth
import platform.CoreVideo.CVPixelBufferLockBaseAddress
import platform.CoreVideo.CVPixelBufferUnlockBaseAddress
import platform.CoreVideo.kCVPixelBufferLock_ReadOnly
import platform.CoreVideo.kCVPixelBufferPixelFormatTypeKey
import platform.CoreVideo.kCVPixelFormatType_32BGRA
import platform.Foundation.CFBridgingRelease
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create
import platform.Foundation.writeToFile

private const val BYTES_PER_PIXEL = 4
private const val GREEN_OFFSET = 1
private const val RED_OFFSET = 2

class IosVideoTrimmerTest : VideoTrimmerPlatformTest() {
    override fun createFileReader(): VideoFileReader = IosVideoFileReader()

    override fun createPartEncoder(): VideoPartEncoder = IosVideoPartEncoder()

    override fun createThumbnailLoader(path: String): VideoThumbnailLoader =
        IosVideoThumbnailLoader(createVideoAsset(path), TEST_THUMBNAIL_HEIGHT_PIXELS)

    override fun writeFile(name: String, bytes: ByteArray): String {
        val path = NSTemporaryDirectory().removeSuffix("/") + "/$name"
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        check(data.writeToFile(path, atomically = true))

        return path
    }

    override fun findFilesStartingWith(path: String): List<String> {
        val folder = path.substringBeforeLast("/")
        val names = NSFileManager.defaultManager.contentsOfDirectoryAtPath(folder, error = null).orEmpty()

        return names.map { "$folder/$it" }.filter { it.startsWith(path) }
    }

    override fun readGreenPictures(path: String): List<Boolean> {
        val asset = createVideoAsset(path)
        val output = AVAssetReaderTrackOutput(
            track = asset.tracksWithMediaType(AVMediaTypeVideo).first() as AVAssetTrack,
            outputSettings = mapOf<Any?, Any?>(
                CFBridgingRelease(kCVPixelBufferPixelFormatTypeKey) to kCVPixelFormatType_32BGRA,
            ),
        )
        val reader = AVAssetReader(asset = asset, error = null).apply {
            addOutput(output)
            startReading()
        }

        return generateSequence { output.copyNextSampleBuffer() }.map(::isGreen).toList().also { reader.cancelReading() }
    }

    @Test
    fun trim_videoWithTwoSounds_keepsOnlyTheEnabledOne() = runBlocking {
        val path = writeFile("two-sounds.mov", twoSoundsVideoBytes())
        val trimmer = SizeLimitedVideoTrimmer(createFileReader(), createPartEncoder())

        val result = assertIs<VideoTrimResult.Success>(trimmer.trim(VideoTrimRequest(path, 0, 1_000)))

        val sounds = createVideoAsset(result.filePath).tracksWithMediaType(AVMediaTypeAudio).filterIsInstance<AVAssetTrack>()
        createPartEncoder().delete(result.filePath)
        assertEquals(1, sounds.size)
        val durationSeconds = CMTimeGetSeconds(sounds.single().timeRange.useContents { duration.readValue() })
        assertTrue(durationSeconds > 0.8, "The sound lasts $durationSeconds seconds")
    }

    @Test
    fun createStandardColorItem_convertsOnlyHdrVideos() {
        val hdrItem = createStandardColorItem(createVideoAsset(writeFile("hdr.mov", hdrVideoBytes())))
        val standardItem = createStandardColorItem(createVideoAsset(writeFile("standard.mov", testVideoBytes())))

        assertEquals(AVVideoTransferFunction_ITU_R_709_2, hdrItem.videoComposition?.colorTransferFunction)
        assertNull(standardItem.videoComposition)
    }

    private fun isGreen(sample: CMSampleBufferRef): Boolean {
        val image = CMSampleBufferGetImageBuffer(sample)
        CVPixelBufferLockBaseAddress(image, kCVPixelBufferLock_ReadOnly)
        val pixels = checkNotNull(CVPixelBufferGetBaseAddress(image)).reinterpret<ByteVar>()
        val row = CVPixelBufferGetHeight(image).toLong() / 2 * CVPixelBufferGetBytesPerRow(image).toLong()
        val pixel = row + CVPixelBufferGetWidth(image).toLong() / 2 * BYTES_PER_PIXEL
        val isGreen = pixels[pixel + GREEN_OFFSET].toUByte() > pixels[pixel + RED_OFFSET].toUByte()
        CVPixelBufferUnlockBaseAddress(image, kCVPixelBufferLock_ReadOnly)
        CFRelease(sample)

        return isGreen
    }
}
