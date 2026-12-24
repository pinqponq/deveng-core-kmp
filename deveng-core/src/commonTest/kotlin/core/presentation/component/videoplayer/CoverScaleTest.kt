package core.presentation.component.videoplayer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoverScaleTest {

    @Test
    fun coverScale_portraitVideoInSquare_growsTheHeight() {
        assertEquals(CoverScale(x = 1f, y = 2f), coverScale(VIEW_EDGE, VIEW_EDGE, videoWidth = 360f, videoHeight = 720))
    }

    @Test
    fun coverScale_landscapeVideoInSquare_growsTheWidth() {
        assertEquals(CoverScale(x = 2f, y = 1f), coverScale(VIEW_EDGE, VIEW_EDGE, videoWidth = 720f, videoHeight = 360))
    }

    @Test
    fun coverScale_squareVideoInWideView_growsTheHeight() {
        assertEquals(CoverScale(x = 1f, y = 2f), coverScale(2 * VIEW_EDGE, VIEW_EDGE, videoWidth = 512f, videoHeight = 512))
    }

    @Test
    fun coverScale_videoWithTheShapeOfTheView_isUnchanged() {
        assertEquals(CoverScale(x = 1f, y = 1f), coverScale(VIEW_EDGE, VIEW_EDGE, videoWidth = 512f, videoHeight = 512))
    }

    @Test
    fun coverScale_withAnUnknownSize_isUnknown() {
        assertNull(coverScale(viewWidth = 0, viewHeight = VIEW_EDGE, videoWidth = 512f, videoHeight = 512))
        assertNull(coverScale(viewWidth = VIEW_EDGE, viewHeight = 0, videoWidth = 512f, videoHeight = 512))
        assertNull(coverScale(viewWidth = VIEW_EDGE, viewHeight = VIEW_EDGE, videoWidth = 0f, videoHeight = 512))
        assertNull(coverScale(viewWidth = VIEW_EDGE, viewHeight = VIEW_EDGE, videoWidth = 512f, videoHeight = 0))
    }

    private companion object {
        const val VIEW_EDGE = 200
    }
}
