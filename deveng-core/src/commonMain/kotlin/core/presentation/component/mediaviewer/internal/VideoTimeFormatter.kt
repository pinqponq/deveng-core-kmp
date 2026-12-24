package core.presentation.component.mediaviewer.internal

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600
private const val TIME_PART_LENGTH = 2

internal fun formatVideoTime(seconds: Float): String {
    val totalSeconds = seconds.toInt()
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = totalSeconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val secondsText = (totalSeconds % SECONDS_PER_MINUTE).toTimePart()

    return if (hours > 0) "$hours:${minutes.toTimePart()}:$secondsText" else "$minutes:$secondsText"
}

private fun Int.toTimePart(): String = toString().padStart(length = TIME_PART_LENGTH, padChar = '0')
