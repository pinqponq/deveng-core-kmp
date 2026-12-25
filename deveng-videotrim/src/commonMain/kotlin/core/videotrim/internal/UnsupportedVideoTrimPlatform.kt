package core.videotrim.internal

import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import core.videotrim.VideoTrimmer

/** For platforms without a video encoder: the web and desktop. */
internal object UnsupportedVideoTrimPlatform : VideoTrimPlatform {
    override val trimmer: VideoTrimmer = UnsupportedVideoTrimmer

    override fun createPlayer(sourcePath: String, metadata: VideoMetadata): VideoTrimPlayer = throwUnsupported()

    override fun createThumbnailLoader(sourcePath: String, heightPixels: Int): VideoThumbnailLoader = throwUnsupported()
}

private object UnsupportedVideoTrimmer : VideoTrimmer {
    override val isSupported: Boolean = false

    override suspend fun readMetadata(sourcePath: String): VideoMetadata = throwUnsupported()

    override suspend fun trim(request: VideoTrimRequest, onProgress: (progress: Float, attempt: Int) -> Unit): VideoTrimResult = VideoTrimResult.Unsupported
}

private fun throwUnsupported(): Nothing =
    throw UnsupportedOperationException("Video trimming works on Android and iOS only")
