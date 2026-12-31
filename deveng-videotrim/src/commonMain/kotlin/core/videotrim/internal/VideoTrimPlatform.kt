package core.videotrim.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimmer

internal interface VideoTrimPlatform {
    val trimmer: VideoTrimmer

    fun createPlayer(sourcePath: String, metadata: VideoMetadata): VideoTrimPlayer

    fun createThumbnailLoader(sourcePath: String, heightPixels: Int): VideoThumbnailLoader
}

internal interface VideoTrimPlayer {
    val positionMillis: Long

    /** True after the last picture of the video was played, until the next [seekTo]. */
    val isAtVideoEnd: Boolean

    /** Also true when the system stopped the sound, for example for a call. */
    val isPaused: Boolean

    fun play()

    fun pause()

    /** Returns when the picture at exactly [positionMillis] is visible. */
    suspend fun seekTo(positionMillis: Long)

    fun release()

    /** Shows the whole picture, upright and in its own shape. [backgroundColor] is visible until the first picture is there. */
    @Composable
    fun Picture(backgroundColor: Color, modifier: Modifier)
}

internal interface VideoThumbnailLoader {
    /** Null when the video has no readable picture near [timeMillis]. */
    suspend fun load(timeMillis: Long): ImageBitmap?

    fun release()
}

@Composable
internal expect fun rememberVideoTrimPlatform(): VideoTrimPlatform

/** Keeps the system's own edge gestures away, so that dragging a handle at the screen edge does not go back. */
internal expect fun Modifier.excludeFromSystemGestures(): Modifier
