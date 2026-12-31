package core.videotrim.internal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoTimeRangeTest {
    private val range = VideoTimeRange(20_000, 60_000)

    @Test
    fun checkTime_includesBothEnds() {
        assertTrue(20_000 in range)
        assertTrue(60_000 in range)
        assertFalse(19_999 in range)
        assertFalse(60_001 in range)
    }

    @Test
    fun convertTimeAndFraction_matchEachOther() {
        assertEquals(30_000, range.timeAt(0.25f))
        assertEquals(0.25f, range.fractionOf(30_000))
        assertEquals(40_000, range.durationMillis)
    }

    @Test
    fun moveStart_staysInsideTheVideoAndKeepsTheShortestLength() {
        assertEquals(VideoTimeRange(5_000, 60_000), range.withStart(5_000, MIN_DURATION))
        assertEquals(VideoTimeRange(0, 60_000), range.withStart(-1, MIN_DURATION))
        assertEquals(VideoTimeRange(59_000, 60_000), range.withStart(70_000, MIN_DURATION))
        assertEquals(VideoTimeRange(0, 500), VideoTimeRange(0, 500).withStart(400, MIN_DURATION))
    }

    @Test
    fun moveEnd_staysInsideTheVideoAndKeepsTheShortestLength() {
        assertEquals(VideoTimeRange(20_000, 80_000), range.withEnd(80_000, MIN_DURATION, VIDEO_DURATION))
        assertEquals(VideoTimeRange(20_000, 100_000), range.withEnd(100_001, MIN_DURATION, VIDEO_DURATION))
        assertEquals(VideoTimeRange(20_000, 21_000), range.withEnd(0, MIN_DURATION, VIDEO_DURATION))
        assertEquals(VideoTimeRange(0, 500), VideoTimeRange(0, 500).withEnd(100, MIN_DURATION, videoDurationMillis = 500))
    }

    @Test
    fun zoom_keepsTheTimeUnderTheFingers() {
        val zoomedRange = range.zoomedBy(zoom = 2f, focusFraction = 0.25f, videoDurationMillis = VIDEO_DURATION)

        assertEquals(VideoTimeRange(25_000, 45_000), zoomedRange)
        assertEquals(range.timeAt(0.25f), zoomedRange.timeAt(0.25f))
    }

    @Test
    fun zoom_staysBetweenOneSecondAndTheWholeVideo() {
        assertEquals(VideoTimeRange(0, VIDEO_DURATION), range.zoomedBy(0.01f, 0.5f, VIDEO_DURATION))
        assertEquals(VideoTimeRange(39_500, 40_500), range.zoomedBy(1_000f, 0.5f, VIDEO_DURATION))
        assertEquals(VideoTimeRange(0, 500), VideoTimeRange(0, 500).zoomedBy(2f, 0.5f, videoDurationMillis = 500))
    }

    @Test
    fun move_staysInsideTheVideo() {
        assertEquals(VideoTimeRange(30_000, 70_000), range.movedBy(10_000, VIDEO_DURATION))
        assertEquals(VideoTimeRange(0, 40_000), range.movedBy(-50_000, VIDEO_DURATION))
        assertEquals(VideoTimeRange(60_000, 100_000), range.movedBy(50_000, VIDEO_DURATION))
    }

    @Test
    fun moveToShow_movesOnlyAsFarAsNeeded() {
        assertEquals(range, range.movedToShow(20_000))
        assertEquals(range, range.movedToShow(60_000))
        assertEquals(VideoTimeRange(10_000, 50_000), range.movedToShow(10_000))
        assertEquals(VideoTimeRange(50_000, 90_000), range.movedToShow(90_000))
    }

    @Test
    fun listThumbnails_forWholeVideo_coversItWithoutGaps() {
        val ranges = thumbnailRanges(VideoTimeRange(0, VIDEO_DURATION), VIDEO_DURATION, thumbnailCount = 4)

        assertEquals(
            listOf(
                VideoTimeRange(0, 25_000),
                VideoTimeRange(25_000, 50_000),
                VideoTimeRange(50_000, 75_000),
                VideoTimeRange(75_000, 100_000),
            ),
            ranges,
        )
    }

    @Test
    fun listThumbnails_forZoomedTimeline_coversOnlyTheVisiblePart() {
        val ranges = thumbnailRanges(VideoTimeRange(30_000, 55_000), VIDEO_DURATION, thumbnailCount = 4)

        assertEquals(listOf(25_000L, 31_250L, 37_500L, 43_750L, 50_000L), ranges.map { it.startMillis })
    }

    @Test
    fun listThumbnails_forAlmostTheSameZoom_keepsTheTimes() {
        val wholeVideo = thumbnailRanges(VideoTimeRange(0, VIDEO_DURATION), VIDEO_DURATION, thumbnailCount = 4)
        val littleZoom = thumbnailRanges(VideoTimeRange(10_000, 90_000), VIDEO_DURATION, thumbnailCount = 4)

        assertEquals(wholeVideo, littleZoom)
    }

    private companion object {
        const val MIN_DURATION = 1_000L
        const val VIDEO_DURATION = 100_000L
    }
}
