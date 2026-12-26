package core.videotrim

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoTrimFormatTest {
    @Test
    fun formatDuration_belowOneHour_showsMinutesSecondsAndTenths() {
        assertEquals("0:00.0", formatVideoTrimDuration(99))
        assertEquals("0:07.4", formatVideoTrimDuration(7_450))
        assertEquals("0:07,4", formatVideoTrimDuration(7_450, decimalSeparator = ','))
        assertEquals("59:59.9", formatVideoTrimDuration(3_599_999))
    }

    @Test
    fun formatDuration_fromOneHour_showsHours() {
        assertEquals("1:00:00.0", formatVideoTrimDuration(3_600_000))
        assertEquals("1:02:03.0", formatVideoTrimDuration(3_723_000))
    }

    @Test
    fun formatMegabytes_roundsUpToOneDecimal() {
        assertEquals("0.0", formatVideoTrimMegabytes(0))
        assertEquals("0.1", formatVideoTrimMegabytes(1))
        assertEquals("8.4", formatVideoTrimMegabytes(8_400_000))
        assertEquals("8.5", formatVideoTrimMegabytes(8_400_001))
        assertEquals("12,0", formatVideoTrimMegabytes(12_000_000, decimalSeparator = ','))
    }
}
