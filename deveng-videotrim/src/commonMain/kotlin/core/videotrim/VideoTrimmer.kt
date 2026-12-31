package core.videotrim

/** Reads and cuts videos without a screen. Get one from [rememberVideoTrimmer]. */
interface VideoTrimmer {
    /** False on the web and on desktop, where [trim] returns [VideoTrimResult.Unsupported]. */
    val isSupported: Boolean

    /** Throws when the file cannot be read as a video. */
    suspend fun readMetadata(sourcePath: String): VideoMetadata

    /**
     * Encodes the requested part into a new MP4 file. The file holds nothing from outside that part, and neither the capture
     * time nor the location of the source. Cancelling the coroutine stops the encoding and deletes the unfinished file.
     *
     * @param onProgress Called on the caller's context with a progress from 0 to 1 and the number of the attempt, which starts
     * at 1. A result over the size limit is encoded again with a lower bit rate, and the progress of that attempt starts at 0.
     */
    suspend fun trim(request: VideoTrimRequest, onProgress: (progress: Float, attempt: Int) -> Unit = { _, _ -> }): VideoTrimResult
}

/**
 * @property sourcePath Path of a file, a `file://` address, or on Android a `content://` address.
 * @property maxSizeBytes Largest size the result may have, or null for no limit.
 */
data class VideoTrimRequest(
    val sourcePath: String,
    val startMillis: Long,
    val endMillis: Long,
    val maxSizeBytes: Long? = null,
) {
    init {
        require(startMillis in 0..<endMillis) { "The part to keep is empty: $startMillis to $endMillis" }
    }
}

sealed interface VideoTrimResult {
    /**
     * @property filePath Path of the new file in the app's temporary folder. The caller deletes the file when it is done.
     * @property sourceMetadata Metadata of the source video, with its capture time and location.
     */
    data class Success(
        val filePath: String,
        val sizeBytes: Long,
        val startMillis: Long,
        val endMillis: Long,
        val sourceMetadata: VideoMetadata,
    ) : VideoTrimResult

    data class Failed(val error: Throwable) : VideoTrimResult

    data object Unsupported : VideoTrimResult
}

/** The requested part does not fit under the size limit at an acceptable quality. */
class VideoTrimSizeLimitException(maxSizeBytes: Long) :
    Exception("The selected part does not fit into $maxSizeBytes bytes")
