package core.presentation.component.mediaviewer.internal

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoTimeFormatterTest {

    @Test
    fun formatVideoTime_underOneMinute_padsSeconds() {
        assertEquals("0:07", formatVideoTime(seconds = 7.9f))
    }

    @Test
    fun formatVideoTime_overOneMinute_showsMinutesWithoutPadding() {
        assertEquals("2:05", formatVideoTime(seconds = 125f))
    }

    @Test
    fun formatVideoTime_atOneHour_startsShowingHours() {
        assertEquals("59:59", formatVideoTime(seconds = 3599f))
        assertEquals("1:00:00", formatVideoTime(seconds = 3600f))
    }

    @Test
    fun formatVideoTime_overOneHour_padsMinutesAndSeconds() {
        assertEquals("1:02:03", formatVideoTime(seconds = 3723f))
    }
}
