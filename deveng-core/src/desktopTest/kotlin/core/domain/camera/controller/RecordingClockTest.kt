package core.domain.camera.controller

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class RecordingClockTest {
    private val timeSource = TestTimeSource()
    private val clock = RecordingClock(timeSource = timeSource)

    @Test
    fun elapsed_withAPause_leavesOutThePausedTime() {
        timeSource += 2.seconds
        clock.pause()
        timeSource += 5.seconds
        clock.resume()
        timeSource += 1.seconds

        assertEquals(expected = 3.seconds, actual = clock.elapsed)
    }

    @Test
    fun resume_whileRunning_keepsTheElapsedTime() {
        timeSource += 2.seconds
        clock.resume()

        assertEquals(expected = 2.seconds, actual = clock.elapsed)
    }
}
