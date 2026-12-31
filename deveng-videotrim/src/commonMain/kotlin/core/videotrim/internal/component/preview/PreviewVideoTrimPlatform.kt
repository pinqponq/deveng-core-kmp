package core.videotrim.internal.component.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import core.videotrim.VideoTrimmer
import core.videotrim.internal.VideoThumbnailLoader
import core.videotrim.internal.VideoTrimPlatform
import core.videotrim.internal.VideoTrimPlayer

internal object PreviewVideoTrimPlatform : VideoTrimPlatform {
    override val trimmer: VideoTrimmer = PreviewVideoTrimmer

    override fun createPlayer(sourcePath: String, metadata: VideoMetadata): VideoTrimPlayer = PreviewVideoTrimPlayer

    override fun createThumbnailLoader(sourcePath: String, heightPixels: Int): VideoThumbnailLoader = PreviewVideoThumbnailLoader
}

private object PreviewVideoTrimmer : VideoTrimmer {
    override val isSupported: Boolean = true

    override suspend fun readMetadata(sourcePath: String) = VideoMetadata(
        durationMillis = 90_000,
        widthPixels = 1920,
        heightPixels = 1080,
        frameRate = 30f,
        videoBitrate = 8_000_000,
        hasAudio = true,
        captureTime = null,
        location = null,
    )

    override suspend fun trim(request: VideoTrimRequest, onProgress: (progress: Float, attempt: Int) -> Unit): VideoTrimResult =
        VideoTrimResult.Unsupported
}

private object PreviewVideoTrimPlayer : VideoTrimPlayer {
    override val positionMillis: Long = 0
    override val isAtVideoEnd: Boolean = false
    override val isPaused: Boolean = true

    override fun play() = Unit

    override fun pause() = Unit

    override suspend fun seekTo(positionMillis: Long) = Unit

    override fun release() = Unit

    @Composable
    override fun Picture(backgroundColor: Color, modifier: Modifier) = Box(modifier = modifier.background(backgroundColor))
}

private object PreviewVideoThumbnailLoader : VideoThumbnailLoader {
    override suspend fun load(timeMillis: Long): ImageBitmap? = null

    override fun release() = Unit
}
