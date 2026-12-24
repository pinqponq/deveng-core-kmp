package core.domain.camera.compose

import kotlin.test.Test
import kotlin.test.assertEquals

class PhoneCameraFrameAspectRatioTest {

    @Test
    fun phoneCameraFrameAspectRatio_uprightScreen_isPortrait() {
        assertEquals(9f / 16f, phoneCameraFrameAspectRatio(screenWidth = 1080, screenHeight = 2400))
    }

    @Test
    fun phoneCameraFrameAspectRatio_sidewaysScreen_isLandscape() {
        assertEquals(16f / 9f, phoneCameraFrameAspectRatio(screenWidth = 2400, screenHeight = 1080))
    }

    @Test
    fun phoneCameraFrameAspectRatio_squareScreen_isPortrait() {
        assertEquals(9f / 16f, phoneCameraFrameAspectRatio(screenWidth = 1080, screenHeight = 1080))
    }
}
