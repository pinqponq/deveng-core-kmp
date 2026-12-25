package core.videotrim.internal

internal enum class VideoTrimPhase {
    LOADING,
    LOAD_FAILED,
    UNSUPPORTED,
    EDITING,
    TRIMMING,
}

internal enum class VideoTrimHandle {
    START,
    END,
}

internal data class VideoTrimUiState(
    val phase: VideoTrimPhase = VideoTrimPhase.LOADING,
    val videoDurationMillis: Long = 0,
    val selection: VideoTimeRange = VideoTimeRange(0, 0),
    val window: VideoTimeRange = VideoTimeRange(0, 0),
    val estimatedSizeBytes: Long = 0,
    val isPlaying: Boolean = false,
    val isDurationLimitErrorVisible: Boolean = false,
    val isSizeLimitErrorVisible: Boolean = false,
    val isTrimFailedErrorVisible: Boolean = false,
    val trimProgress: Float = 0f,
) {
    val isConfirmEnabled: Boolean = !isDurationLimitErrorVisible && !isSizeLimitErrorVisible
}
