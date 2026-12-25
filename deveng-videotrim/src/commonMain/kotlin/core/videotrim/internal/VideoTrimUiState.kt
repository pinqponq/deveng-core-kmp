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

private const val THUMBNAIL_COUNT = 8
private const val PERCENT = 100

internal data class VideoTrimUiState(
    val phase: VideoTrimPhase = VideoTrimPhase.LOADING,
    val videoDurationMillis: Long = 0,
    val selection: VideoTimeRange = VideoTimeRange(0, 0),
    val window: VideoTimeRange = VideoTimeRange(0, 0),
    val estimatedSizeBytes: Long = 0,
    val isPictureVisible: Boolean = false,
    val isPlaying: Boolean = false,
    val isDurationLimitErrorVisible: Boolean = false,
    val isSizeLimitErrorVisible: Boolean = false,
    val isTrimFailedErrorVisible: Boolean = false,
    val trimProgress: Float = 0f,
    val isTrimRetry: Boolean = false,
) {
    val isConfirmEnabled: Boolean = !isDurationLimitErrorVisible && !isSizeLimitErrorVisible
    val isStartHandleVisible: Boolean = selection.startMillis in window
    val isEndHandleVisible: Boolean = selection.endMillis in window
    val trimProgressPercent: Int = (trimProgress * PERCENT).toInt()
    val thumbnailRanges: List<VideoTimeRange> by lazy(LazyThreadSafetyMode.NONE) {
        thumbnailRanges(window, videoDurationMillis, THUMBNAIL_COUNT)
    }
    val thumbnailTimesMillis: List<Long> by lazy(LazyThreadSafetyMode.NONE) { thumbnailRanges.map(VideoTimeRange::startMillis) }
}
