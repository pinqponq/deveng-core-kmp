package core.videotrim

/**
 * Every text of [VideoTrimScreen]. The module holds no text of its own.
 *
 * @property selectionDuration Text for the length of the selection, for example built with [formatVideoTrimDuration].
 * @property estimatedSize Text for the expected file size, for example built with [formatVideoTrimMegabytes].
 * @property trimProgress Text for the progress in percent, from 0 to 100.
 */
data class VideoTrimTexts(
    val title: String,
    val closeButtonDescription: String,
    val videoDescription: String,
    val playButtonDescription: String,
    val pauseButtonDescription: String,
    val startHandleDescription: String,
    val endHandleDescription: String,
    val selectionDuration: (durationMillis: Long) -> String,
    val estimatedSize: (sizeBytes: Long) -> String,
    val durationLimitExceeded: String,
    val sizeLimitExceeded: String,
    val confirmButton: String,
    val trimProgress: (percent: Int) -> String,
    val cancelButton: String,
    val trimFailed: String,
    val loadFailed: String,
    val retryButton: String,
    val unsupported: String,
)
