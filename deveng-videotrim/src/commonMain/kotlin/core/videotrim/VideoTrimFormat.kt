package core.videotrim

private const val MILLIS_PER_TENTH = 100L
private const val TENTHS_PER_SECOND = 10L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
private const val BYTES_PER_MEGABYTE = 1_000_000L
private const val TENTHS_PER_MEGABYTE = 10L
private const val TIME_PART_LENGTH = 2

/** For example `0:07.4` or `1:02:03.0`. */
fun formatVideoTrimDuration(durationMillis: Long, decimalSeparator: Char = '.'): String {
    val totalTenths = durationMillis / MILLIS_PER_TENTH
    val totalSeconds = totalTenths / TENTHS_PER_SECOND
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = totalSeconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val seconds = (totalSeconds % SECONDS_PER_MINUTE).toTimePart()
    val minutesAndSeconds = if (hours > 0) "$hours:${minutes.toTimePart()}:$seconds" else "$minutes:$seconds"

    return "$minutesAndSeconds$decimalSeparator${totalTenths % TENTHS_PER_SECOND}"
}

/** Megabytes (1,000,000 bytes) with one decimal and without a unit, rounded up. For example `8.4`. */
fun formatVideoTrimMegabytes(sizeBytes: Long, decimalSeparator: Char = '.'): String {
    val bytesPerTenth = BYTES_PER_MEGABYTE / TENTHS_PER_MEGABYTE
    val tenths = (sizeBytes + bytesPerTenth - 1) / bytesPerTenth

    return "${tenths / TENTHS_PER_MEGABYTE}$decimalSeparator${tenths % TENTHS_PER_MEGABYTE}"
}

private fun Long.toTimePart(): String = toString().padStart(length = TIME_PART_LENGTH, padChar = '0')
