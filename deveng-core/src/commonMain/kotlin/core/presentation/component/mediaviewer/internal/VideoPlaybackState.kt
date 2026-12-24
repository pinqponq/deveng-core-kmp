package core.presentation.component.mediaviewer.internal

/**
 * What a video's controls show. [durationSeconds] is null until the video's metadata has loaded.
 */
internal data class VideoPlaybackState(
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val positionSeconds: Float = 0f,
    val durationSeconds: Float? = null,
)
