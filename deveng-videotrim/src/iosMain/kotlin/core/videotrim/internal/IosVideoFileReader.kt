@file:OptIn(ExperimentalForeignApi::class)

package core.videotrim.internal

import core.videotrim.VideoLocation
import core.videotrim.VideoMetadata
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataCommonKeyLocation
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.AVAssetTrack
import platform.AVFoundation.commonKey
import platform.AVFoundation.commonMetadata
import platform.AVFoundation.creationDate
import platform.AVFoundation.dateValue
import platform.AVFoundation.duration
import platform.AVFoundation.estimatedDataRate
import platform.AVFoundation.naturalSize
import platform.AVFoundation.nominalFrameRate
import platform.AVFoundation.preferredTransform
import platform.AVFoundation.stringValue
import platform.AVFoundation.tracksWithMediaType
import platform.CoreGraphics.CGRectApplyAffineTransform
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.timeIntervalSince1970

private const val DEFAULT_FRAME_RATE = 30f
private const val MILLIS_PER_SECOND = 1_000

internal class IosVideoFileReader : VideoFileReader {
    override suspend fun readSizeBytes(filePath: String): Long = withContext(Dispatchers.IO) {
        val attributes = NSFileManager.defaultManager.attributesOfItemAtPath(filePath, error = null)
        val fileSize = checkNotNull(attributes?.get(NSFileSize) as? NSNumber) { "The size of $filePath cannot be read" }
        fileSize.longLongValue
    }

    override suspend fun readMetadata(sourcePath: String): VideoMetadata = withContext(Dispatchers.IO) {
        val asset = createVideoAsset(sourcePath)
        val videoTrack = checkNotNull(asset.tracksWithMediaType(AVMediaTypeVideo).firstOrNull() as? AVAssetTrack) {
            "The file has no video track"
        }
        val (width, height) = videoTrack.uprightSize()

        VideoMetadata(
            durationMillis = asset.duration.toMillis().also { check(it > 0) { "The video has no length" } },
            widthPixels = width,
            heightPixels = height,
            frameRate = videoTrack.nominalFrameRate.takeIf { it > 0f } ?: DEFAULT_FRAME_RATE,
            videoBitrate = videoTrack.estimatedDataRate.takeIf { it > 0f }?.toLong(),
            hasAudio = asset.tracksWithMediaType(AVMediaTypeAudio).isNotEmpty(),
            captureTime = asset.readCaptureTime(),
            location = asset.readLocation(),
        )
    }

    private fun AVAssetTrack.uprightSize(): Pair<Int, Int> {
        val storedPicture = naturalSize.useContents { CGRectMake(0.0, 0.0, width, height) }

        return CGRectApplyAffineTransform(storedPicture, preferredTransform)
            .useContents { abs(size.width).roundToInt() to abs(size.height).roundToInt() }
    }

    private fun AVURLAsset.readCaptureTime(): Instant? {
        val secondsSince1970 = creationDate?.dateValue?.timeIntervalSince1970 ?: return null

        return Instant.fromEpochMilliseconds((secondsSince1970 * MILLIS_PER_SECOND).toLong()).takeIfRecorded()
    }

    private fun AVURLAsset.readLocation(): VideoLocation? = commonMetadata
        .filterIsInstance<AVMetadataItem>()
        .firstOrNull { it.commonKey == AVMetadataCommonKeyLocation }
        ?.stringValue
        ?.let(::parseVideoLocation)
}
