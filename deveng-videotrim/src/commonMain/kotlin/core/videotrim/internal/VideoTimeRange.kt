package core.videotrim.internal

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.roundToLong

private const val MIN_WINDOW_MILLIS = 1_000L

/** A part of the video: the selection, or the part of the timeline that is visible. */
internal data class VideoTimeRange(
    val startMillis: Long,
    val endMillis: Long,
) {
    val durationMillis: Long = endMillis - startMillis

    operator fun contains(timeMillis: Long): Boolean = timeMillis in startMillis..endMillis

    fun timeAt(fraction: Float): Long = startMillis + (durationMillis * fraction.toDouble()).roundToLong()

    fun fractionOf(timeMillis: Long): Float = ((timeMillis - startMillis).toDouble() / durationMillis).toFloat()

    fun withStart(timeMillis: Long, minDurationMillis: Long): VideoTimeRange =
        copy(startMillis = timeMillis.coerceIn(0, (endMillis - minDurationMillis).coerceAtLeast(0)))

    fun withEnd(timeMillis: Long, minDurationMillis: Long, videoDurationMillis: Long): VideoTimeRange =
        copy(endMillis = timeMillis.coerceIn((startMillis + minDurationMillis).coerceAtMost(videoDurationMillis), videoDurationMillis))

    /** The time under [focusFraction] stays where it is. */
    fun zoomedBy(zoom: Float, focusFraction: Float, videoDurationMillis: Long): VideoTimeRange {
        val shortestWindowMillis = MIN_WINDOW_MILLIS.coerceAtMost(videoDurationMillis)
        val newDurationMillis = (durationMillis / zoom.toDouble()).roundToLong().coerceIn(shortestWindowMillis, videoDurationMillis)
        val newStartMillis = timeAt(focusFraction) - (newDurationMillis * focusFraction.toDouble()).roundToLong()

        return startingAt(newStartMillis, newDurationMillis, videoDurationMillis)
    }

    fun movedBy(deltaMillis: Long, videoDurationMillis: Long): VideoTimeRange =
        startingAt(startMillis + deltaMillis, durationMillis, videoDurationMillis)

    fun movedToShow(timeMillis: Long): VideoTimeRange = when {
        timeMillis < startMillis -> VideoTimeRange(timeMillis, timeMillis + durationMillis)
        timeMillis > endMillis -> VideoTimeRange(timeMillis - durationMillis, timeMillis)
        else -> this
    }

    private fun startingAt(startMillis: Long, durationMillis: Long, videoDurationMillis: Long): VideoTimeRange {
        val fittingStartMillis = startMillis.coerceIn(0, videoDurationMillis - durationMillis)

        return VideoTimeRange(fittingStartMillis, fittingStartMillis + durationMillis)
    }
}

/**
 * The parts of the video that get one thumbnail each. Only parts inside [window] are listed. Their length halves with every
 * doubling of the zoom, so moving the window or zooming a little keeps the thumbnails that are already loaded.
 */
internal fun thumbnailRanges(window: VideoTimeRange, videoDurationMillis: Long, thumbnailCount: Int): List<VideoTimeRange> {
    val zoomLevel = floor(log2(videoDurationMillis.toDouble() / window.durationMillis)).toInt()
    val partCount = thumbnailCount.toLong() shl zoomLevel
    val partMillis = videoDurationMillis.toDouble() / partCount
    val firstIndex = floor(window.startMillis / partMillis).toLong()
    val lastIndex = ceil(window.endMillis / partMillis).toLong().coerceAtMost(partCount) - 1

    return (firstIndex..lastIndex).map { index ->
        VideoTimeRange((index * partMillis).roundToLong(), ((index + 1) * partMillis).roundToLong())
    }
}
