package core.videotrim.internal.component

import core.videotrim.internal.VideoTimeRange
import core.videotrim.internal.VideoTrimHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The handles are 20 px wide, which leaves 200 px for the 200 seconds of the video: one second is one pixel. */
class VideoTimelineGeometryTest {
    private val geometry = VideoTimelineGeometry(widthPixels = 240f, handleWidthPixels = 20f)
    private val wholeVideo = VideoTimeRange(0, 200_000)
    private val selection = VideoTimeRange(50_000, 100_000)

    @Test
    fun times_lieBetweenTheHandles() {
        assertEquals(20f, geometry.xOf(0, wholeVideo))
        assertEquals(220f, geometry.xOf(200_000, wholeVideo))
        assertEquals(0.25f, geometry.fractionAt(70f))
        assertEquals(200f, geometry.contentWidthPixels)
    }

    @Test
    fun handles_sitOutsideTheSelection() {
        assertEquals(60f, geometry.startHandleCenter(selection, wholeVideo))
        assertEquals(130f, geometry.endHandleCenter(selection, wholeVideo))
        assertEquals(70f, geometry.handleEdge(VideoTrimHandle.START, selection, wholeVideo))
        assertEquals(120f, geometry.handleEdge(VideoTrimHandle.END, selection, wholeVideo))
    }

    @Test
    fun handleNear_returnsTheNearestHandleWithinReach() {
        assertEquals(VideoTrimHandle.START, handleNear(36f))
        assertNull(handleNear(35f))
        assertEquals(VideoTrimHandle.START, handleNear(84f))
        assertNull(handleNear(85f))
        assertEquals(VideoTrimHandle.END, handleNear(106f))
        assertEquals(VideoTrimHandle.END, handleNear(154f))
        assertNull(handleNear(155f))
        assertEquals(VideoTrimHandle.START, handleNear(95f, reachPixels = 40f), "Both are equally near")
    }

    @Test
    fun handleNear_outsideTheWindow_isIgnored() {
        val window = VideoTimeRange(51_000, 151_000)

        assertNull(geometry.handleNear(20f, selection, window, reachPixels = 24f))
        assertEquals(VideoTrimHandle.END, geometry.handleNear(120f, selection, window, reachPixels = 24f))
        assertNull(geometry.handleNear(220f, selection, VideoTimeRange(0, 99_000), reachPixels = 24f))
    }

    private fun handleNear(x: Float, reachPixels: Float = 24f): VideoTrimHandle? =
        geometry.handleNear(x, selection, wholeVideo, reachPixels)
}
