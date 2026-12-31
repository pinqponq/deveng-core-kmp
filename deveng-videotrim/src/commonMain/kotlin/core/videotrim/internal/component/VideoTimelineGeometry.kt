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

    fun handleEdge(handle: VideoTrimHandle, selection: VideoTimeRange, window: VideoTimeRange): Float = when (handle) {
        VideoTrimHandle.START -> xOf(selection.startMillis, window)
        VideoTrimHandle.END -> xOf(selection.endMillis, window)
    }

    fun handleNear(x: Float, selection: VideoTimeRange, window: VideoTimeRange, reachPixels: Float): VideoTrimHandle? {
        val distances = buildMap {
            if (selection.startMillis in window) put(VideoTrimHandle.START, abs(x - startHandleCenter(selection, window)))
            if (selection.endMillis in window) put(VideoTrimHandle.END, abs(x - endHandleCenter(selection, window)))
        }

        return distances.filterValues { it <= reachPixels }.minByOrNull { it.value }?.key
    }
}
