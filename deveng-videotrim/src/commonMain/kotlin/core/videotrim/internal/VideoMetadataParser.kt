package core.videotrim.internal

import core.videotrim.VideoLocation
import kotlin.time.Instant

private val COMPACT_TIME = Regex("""(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})(\.\d+)?Z""")
private val LOCATION = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?).*""")

/** Reads a time such as `20240102T030405.000Z`. */
internal fun parseCompactCaptureTime(text: String): Instant? {
    val (year, month, day, hour, minute, second) = COMPACT_TIME.matchEntire(text)?.destructured ?: return null

    return Instant.parseOrNull("$year-$month-${day}T$hour:$minute:${second}Z")?.takeIfRecorded()
}

/** Cameras without a clock leave the time at the start of 1904, where the MP4 format begins to count. */
internal fun Instant.takeIfRecorded(): Instant? = takeIf { it > Instant.fromEpochSeconds(0) }

/** Reads an ISO 6709 location in degrees such as `+41.0082+028.9784+012.3/`. */
internal fun parseVideoLocation(text: String): VideoLocation? {
    val (latitude, longitude) = LOCATION.matchEntire(text)?.destructured ?: return null

    return VideoLocation(latitude = latitude.toDouble(), longitude = longitude.toDouble())
}
