package core.videotrim

import kotlin.time.Instant

/**
 * What the source file says about itself.
 *
 * @property widthPixels Width of the upright picture, after the rotation stored in the file is applied.
 * @property heightPixels Height of the upright picture, after the rotation stored in the file is applied.
 * @property videoBitrate Bits per second of the picture track, or null when the file does not say.
 * @property captureTime When the video was recorded, or null when the file does not say.
 * @property location Where the video was recorded, or null when the file does not say. Android removes the location from a
 * `content://` address unless the app holds `ACCESS_MEDIA_LOCATION` and asks for the original file.
 */
data class VideoMetadata(
    val durationMillis: Long,
    val widthPixels: Int,
    val heightPixels: Int,
    val frameRate: Float,
    val videoBitrate: Long?,
    val hasAudio: Boolean,
    val captureTime: Instant?,
    val location: VideoLocation?,
)

data class VideoLocation(
    val latitude: Double,
    val longitude: Double,
)
