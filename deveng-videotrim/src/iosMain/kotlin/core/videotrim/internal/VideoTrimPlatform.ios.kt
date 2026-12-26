@file:OptIn(ExperimentalForeignApi::class)

package core.videotrim.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimmer
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.AVURLAssetPreferPreciseDurationAndTimingKey
import platform.CoreMedia.CMTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSURL

private const val MILLIS_PER_SECOND = 1_000

@Composable
internal actual fun rememberVideoTrimPlatform(): VideoTrimPlatform = IosVideoTrimPlatform

private object IosVideoTrimPlatform : VideoTrimPlatform {
    override val trimmer: VideoTrimmer = SizeLimitedVideoTrimmer(
        fileReader = IosVideoFileReader(),
        partEncoder = IosVideoPartEncoder(),
    )

    override fun createPlayer(sourcePath: String, metadata: VideoMetadata): VideoTrimPlayer = IosVideoTrimPlayer(
        asset = createVideoAsset(sourcePath),
        pictureAspectRatio = metadata.widthPixels.toFloat() / metadata.heightPixels,
    )

    override fun createThumbnailLoader(sourcePath: String, heightPixels: Int): VideoThumbnailLoader =
        IosVideoThumbnailLoader(createVideoAsset(sourcePath), heightPixels)
}

internal fun createVideoAsset(sourcePath: String): AVURLAsset {
    val url = if (sourcePath.startsWith("/")) NSURL.fileURLWithPath(sourcePath) else NSURL.URLWithString(sourcePath)

    return AVURLAsset(
        uRL = requireNotNull(url) { "Not a file address: $sourcePath" },
        options = mapOf<Any?, Any?>(AVURLAssetPreferPreciseDurationAndTimingKey to true),
    )
}

internal fun Long.toMediaTime(): CValue<CMTime> = CMTimeMake(value = this, timescale = MILLIS_PER_SECOND)

internal fun CValue<CMTime>.toMillis(): Long = (CMTimeGetSeconds(this) * MILLIS_PER_SECOND).toLong()

internal actual fun Modifier.excludeFromSystemGestures(): Modifier = this
