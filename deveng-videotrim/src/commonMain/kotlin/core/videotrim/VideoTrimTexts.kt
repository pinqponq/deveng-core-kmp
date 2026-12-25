package core.videotrim

/**
 * Every text of [VideoTrimScreen]. The module holds no text of its own.
 *
 * @property selectionDuration Text for the length of the selection, for example built with [formatVideoTrimDuration].
 * @property estimatedSize Text for the expected file size, for example built with [formatVideoTrimMegabytes].
 * @property timelineTime Text for a time on the timeline. Change it when the language needs another decimal separator.
 * @property trimProgress Text for the progress in percent, from 0 to 100.
 * @property trimRetryProgress Same as [trimProgress], while the video is encoded once more because the first result was over
 * the size limit.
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
    val trimRetryProgress: (percent: Int) -> String,
    val cancelButton: String,
    val trimFailed: String,
    val loadFailed: String,
    val retryButton: String,
    val unsupported: String,
    val timelineTime: (timeMillis: Long) -> String = { formatVideoTrimDuration(it) },
)
