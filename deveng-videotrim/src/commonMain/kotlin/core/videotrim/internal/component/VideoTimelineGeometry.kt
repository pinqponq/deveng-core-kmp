package core.videotrim.internal.component

import core.videotrim.internal.VideoTimeRange
import core.videotrim.internal.VideoTrimHandle
import kotlin.math.abs

/** Places times on the timeline. The handles sit outside the selection, so both ends keep room for one. */
internal data class VideoTimelineGeometry(
    val widthPixels: Float,
    val handleWidthPixels: Float,
) {
    val contentWidthPixels: Float = widthPixels - 2 * handleWidthPixels

    fun xOf(timeMillis: Long, window: VideoTimeRange): Float =
        handleWidthPixels + window.fractionOf(timeMillis) * contentWidthPixels

    fun fractionAt(x: Float): Float = (x - handleWidthPixels) / contentWidthPixels

    fun startHandleCenter(selection: VideoTimeRange, window: VideoTimeRange): Float =
        xOf(selection.startMillis, window) - handleWidthPixels / 2

    fun endHandleCenter(selection: VideoTimeRange, window: VideoTimeRange): Float =
        xOf(selection.endMillis, window) + handleWidthPixels / 2

    /** Where the handle touches the selection. */
    fun handleEdge(handle: VideoTrimHandle, selection: VideoTimeRange, window: VideoTimeRange): Float = when (handle) {
        VideoTrimHandle.START -> xOf(selection.startMillis, window)
        VideoTrimHandle.END -> xOf(selection.endMillis, window)
    }

    fun handleNear(x: Float, selection: VideoTimeRange, window: VideoTimeRange, reachPixels: Float): VideoTrimHandle? {
        val startDistance = abs(x - startHandleCenter(selection, window))
        val endDistance = abs(x - endHandleCenter(selection, window))
        val nearestHandle = if (startDistance <= endDistance) VideoTrimHandle.START else VideoTrimHandle.END

        return nearestHandle.takeIf { minOf(startDistance, endDistance) <= reachPixels }
    }
}
