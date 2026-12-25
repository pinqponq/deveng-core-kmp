package core.videotrim

private const val DEFAULT_MIN_DURATION_MILLIS = 1_000L

/**
 * Limits of the trimmed video. A limit that is null does not apply.
 *
 * @property maxSizeBytes Largest file size the result may have.
 * @property maxDurationMillis Longest selection the user may confirm.
 * @property minDurationMillis Shortest selection the handles allow. A video that is shorter keeps its whole length.
 */
data class VideoTrimLimits(
    val maxSizeBytes: Long? = null,
    val maxDurationMillis: Long? = null,
    val minDurationMillis: Long = DEFAULT_MIN_DURATION_MILLIS,
) {
    init {
        require(maxSizeBytes == null || maxSizeBytes > 0) { "maxSizeBytes must be positive: $maxSizeBytes" }
        require(minDurationMillis > 0) { "minDurationMillis must be positive: $minDurationMillis" }
        require(maxDurationMillis == null || maxDurationMillis >= minDurationMillis) {
            "maxDurationMillis ($maxDurationMillis) must not be below minDurationMillis ($minDurationMillis)"
        }
    }
}
