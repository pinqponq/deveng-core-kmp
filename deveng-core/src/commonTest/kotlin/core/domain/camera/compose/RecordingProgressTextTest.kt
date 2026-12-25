package core.domain.camera.compose

import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingProgressTextTest {

    @Test
    fun formatRecordingProgress_withMaxDuration_showsElapsedAndMax() {
        assertEquals("0:02 / 0:35", formatRecordingProgress(elapsedMs = 2_000L, maxDurationMs = 35_000L))
    }

    @Test
    fun formatRecordingProgress_withoutMaxDuration_showsElapsedOnly() {
        assertEquals("1:05", formatRecordingProgress(elapsedMs = 65_999L, maxDurationMs = 0L))
    }
}
