package core.videotrim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VideoTrimLimitsTest {
    @Test
    fun createLimits_withoutArguments_allowsOneSecondAndMore() {
        val limits = VideoTrimLimits()

        assertEquals(VideoTrimLimits(maxSizeBytes = null, maxDurationMillis = null, minDurationMillis = 1_000), limits)
    }

    @Test
    fun createLimits_withSmallestValidValues_succeeds() {
        VideoTrimLimits(maxSizeBytes = 1, maxDurationMillis = 1, minDurationMillis = 1)
    }

    @Test
    fun createLimits_withoutRoomForAnyVideo_fails() {
        assertFailsWith<IllegalArgumentException> { VideoTrimLimits(maxSizeBytes = 0) }
        assertFailsWith<IllegalArgumentException> { VideoTrimLimits(minDurationMillis = 0) }
        assertFailsWith<IllegalArgumentException> { VideoTrimLimits(maxDurationMillis = 999, minDurationMillis = 1_000) }
    }

    @Test
    fun createRequest_withEmptyOrNegativePart_fails() {
        VideoTrimRequest("video.mp4", startMillis = 0, endMillis = 1)

        assertFailsWith<IllegalArgumentException> { VideoTrimRequest("video.mp4", startMillis = 5, endMillis = 5) }
        assertFailsWith<IllegalArgumentException> { VideoTrimRequest("video.mp4", startMillis = -1, endMillis = 5) }
    }
}
