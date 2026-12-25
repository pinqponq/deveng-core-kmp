package core.videotrim.internal

import core.videotrim.VideoMetadata
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

private const val BITS_PER_BYTE = 8
private const val MILLIS_PER_SECOND = 1_000.0
private const val AUDIO_BITRATE = 128_000
private const val PREFERRED_BITS_PER_PIXEL = 0.15
private const val MINIMUM_BITS_PER_PIXEL = 0.04

// Encoders miss the requested bit rate by a few percent, and the container needs some space too.
private const val SIZE_LIMIT_SHARE = 0.92

private val SHORT_SIDES_PIXELS = listOf(2160, 1440, 1080, 720, 540, 480, 360)
private val RETRY_SHORT_SIDES_PIXELS = SHORT_SIDES_PIXELS + 240

internal data class VideoEncodingPlan(
    val widthPixels: Int,
    val heightPixels: Int,
    val videoBitrate: Int,
    val audioBitrate: Int?,
    val estimatedSizeBytes: Long,
    val estimatedAudioSizeBytes: Long,
    /** The encoder must not write more than [videoBitrate] to improve the quality, because the size limit has no room for it. */
    val isBitrateStrict: Boolean,
)

/**
 * Chooses the picture size and bit rate of the result. The source size and a high bit rate are kept while they fit under
 * the size limit. Below that the bit rate goes down first, and the picture gets smaller when the bit rate would be too low
 * for its size.
 */
internal object VideoEncodingPlanner {
    /**
     * Null when the part does not fit under [maxSizeBytes] even with the smallest picture. Another attempt with
     * [retryVideoBitrate] accepts a lower quality instead, because the user was already told that the part fits.
     */
    fun createPlan(
        metadata: VideoMetadata,
        durationMillis: Long,
        maxSizeBytes: Long?,
        retryVideoBitrate: Int? = null,
    ): VideoEncodingPlan? {
        val preferredBitrate = metadata.preferredVideoBitrate()
        val fittingBitrate = maxSizeBytes?.let { limit ->
            limit * SIZE_LIMIT_SHARE * BITS_PER_BYTE / durationMillis.toSeconds() - metadata.audioBitrate()
        }
        val videoBitrate = listOfNotNull(preferredBitrate, fittingBitrate, retryVideoBitrate?.toDouble()).min()
        if (videoBitrate < 1) return null
        val pictureSizes = metadata.pictureSizes(if (retryVideoBitrate == null) SHORT_SIDES_PIXELS else RETRY_SHORT_SIDES_PIXELS)
        val pictureSize = pictureSizes.firstOrNull { videoBitrate >= metadata.minimumVideoBitrate(it) }
            ?: pictureSizes.last().takeIf { retryVideoBitrate != null }
            ?: return null

        return VideoEncodingPlan(
            widthPixels = pictureSize.widthPixels,
            heightPixels = pictureSize.heightPixels,
            videoBitrate = videoBitrate.toInt(),
            audioBitrate = AUDIO_BITRATE.takeIf { metadata.hasAudio },
            estimatedSizeBytes = metadata.sizeBytes(videoBitrate, durationMillis),
            estimatedAudioSizeBytes = metadata.sizeBytes(videoBitrate = 0.0, durationMillis),
            isBitrateStrict = retryVideoBitrate != null || (fittingBitrate != null && fittingBitrate < metadata.highVideoBitrate()),
        )
    }

    /** Above [maxSizeBytes] when the part does not fit. */
    fun estimateSizeBytes(metadata: VideoMetadata, durationMillis: Long, maxSizeBytes: Long?): Long {
        val plan = createPlan(metadata, durationMillis, maxSizeBytes)
        if (plan != null) return plan.estimatedSizeBytes

        val smallestSizeBytes = metadata.sizeBytes(metadata.smallestVideoBitrate(), durationMillis)

        return ceil(smallestSizeBytes / SIZE_LIMIT_SHARE).toLong()
    }

    fun longestFittingDurationMillis(metadata: VideoMetadata, maxSizeBytes: Long): Long {
        val smallestBitrate = metadata.smallestVideoBitrate() + metadata.audioBitrate()

        return (maxSizeBytes * SIZE_LIMIT_SHARE * BITS_PER_BYTE / smallestBitrate * MILLIS_PER_SECOND).toLong()
    }

    private fun VideoMetadata.sizeBytes(videoBitrate: Double, durationMillis: Long): Long =
        ceil((videoBitrate + audioBitrate()) * durationMillis.toSeconds() / BITS_PER_BYTE).toLong()

    private fun VideoMetadata.audioBitrate(): Int = if (hasAudio) AUDIO_BITRATE else 0

    private fun VideoMetadata.pixelsPerSecond(): Double = widthPixels.toDouble() * heightPixels * frameRate

    private fun VideoMetadata.highVideoBitrate(): Double = pixelsPerSecond() * PREFERRED_BITS_PER_PIXEL

    private fun VideoMetadata.preferredVideoBitrate(): Double =
        min(highVideoBitrate(), videoBitrate?.toDouble() ?: Double.MAX_VALUE)

    // A source that already uses fewer bits, for example a screen recording, does not need more than it has.
    private fun VideoMetadata.minimumVideoBitrate(pictureSize: PictureSize): Double {
        val sourceBitsPerPixel = preferredVideoBitrate() / pixelsPerSecond()

        return pictureSize.pixelCount * frameRate * min(MINIMUM_BITS_PER_PIXEL, sourceBitsPerPixel)
    }

    private fun VideoMetadata.smallestVideoBitrate(): Double = minimumVideoBitrate(pictureSizes().last())

    private fun VideoMetadata.pictureSizes(shortSidesPixels: List<Int> = SHORT_SIDES_PIXELS): List<PictureSize> {
        val shortSide = min(widthPixels, heightPixels)
        val smallerSizes = shortSidesPixels.filter { it < shortSide }.map { smallerShortSide ->
            val scale = smallerShortSide.toDouble() / shortSide
            PictureSize((widthPixels * scale).toEvenPixels(), (heightPixels * scale).toEvenPixels())
        }

        return listOf(PictureSize(widthPixels.toDouble().toEvenPixels(), heightPixels.toDouble().toEvenPixels())) + smallerSizes
    }

    // H.264 stores the color of two by two pixels together, so both sides have to be even.
    private fun Double.toEvenPixels(): Int = (this / 2).roundToInt().coerceAtLeast(1) * 2

    private fun Long.toSeconds(): Double = this / MILLIS_PER_SECOND

    private data class PictureSize(val widthPixels: Int, val heightPixels: Int) {
        val pixelCount: Double = widthPixels.toDouble() * heightPixels
    }
}
