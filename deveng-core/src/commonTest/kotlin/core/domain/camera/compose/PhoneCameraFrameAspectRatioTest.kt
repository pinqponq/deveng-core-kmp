package core.domain.camera.compose

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

class PhoneCameraFrameAspectRatioTest {

    @Test
    fun phoneCameraFrameAspectRatio_uprightWindow_isPortrait() {
        assertEquals(9f / 16f, phoneCameraFrameAspectRatio(IntSize(width = 1080, height = 2400)))
    }

    @Test
    fun phoneCameraFrameAspectRatio_sidewaysWindow_isLandscape() {
        assertEquals(16f / 9f, phoneCameraFrameAspectRatio(IntSize(width = 2400, height = 1080)))
    }

    @Test
    fun phoneCameraFrameAspectRatio_squareWindow_isPortrait() {
        assertEquals(9f / 16f, phoneCameraFrameAspectRatio(IntSize(width = 1080, height = 1080)))
    }
}
