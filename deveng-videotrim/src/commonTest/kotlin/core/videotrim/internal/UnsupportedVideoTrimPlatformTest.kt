package core.videotrim.internal

import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.test.runTest

class UnsupportedVideoTrimPlatformTest {
    @Test
    fun trim_returnsUnsupported() = runTest {
        val trimmer = UnsupportedVideoTrimPlatform.trimmer

        assertFalse(trimmer.isSupported)
        assertEquals(VideoTrimResult.Unsupported, trimmer.trim(VideoTrimRequest("video.mp4", 0, 1_000)))
        assertFailsWith<UnsupportedOperationException> { trimmer.readMetadata("video.mp4") }
    }
}
