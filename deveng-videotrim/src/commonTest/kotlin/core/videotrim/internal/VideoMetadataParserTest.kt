package core.videotrim.internal

import core.videotrim.VideoLocation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class VideoMetadataParserTest {
    @Test
    fun parseCaptureTime_withCompactTime_returnsTheInstant() {
        assertEquals(Instant.parse("2024-01-02T03:04:05Z"), parseCompactCaptureTime("20240102T030405.000Z"))
        assertEquals(Instant.parse("2024-01-02T03:04:05Z"), parseCompactCaptureTime("20240102T030405Z"))
    }

    @Test
    fun parseCaptureTime_withoutARecordedTime_returnsNull() {
        assertNull(parseCompactCaptureTime("19040101T000000.000Z"))
        assertNull(parseCompactCaptureTime("19700101T000000.000Z"))
        assertNull(parseCompactCaptureTime("20241399T000000.000Z"))
        assertNull(parseCompactCaptureTime("yesterday"))
    }

    @Test
    fun parseLocation_withDegrees_returnsBothCoordinates() {
        assertEquals(VideoLocation(41.0082, 28.9784), parseVideoLocation("+41.0082+028.9784/"))
        assertEquals(VideoLocation(-33.8, -70.0), parseVideoLocation("-33.8-070+012.3CRSWGS_84/"))
    }

    @Test
    fun parseLocation_withOtherText_returnsNull() {
        assertNull(parseVideoLocation("Istanbul"))
    }
}
