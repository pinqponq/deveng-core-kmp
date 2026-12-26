package core.presentation.component.videoplayer

import android.graphics.Matrix
import androidx.media3.common.VideoSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoverTextureViewTest {
    private var firstFrameShownCount = 0

    @Test
    fun showFirstFrame_beforeTheVideoSize_staysHiddenUntilTheCropIsSet() = runOnMainThread {
        val view = createLaidOutView()

        view.showFirstFrame()
        assertHidden(view)

        view.showVideoSize(PORTRAIT_VIDEO_SIZE)
        assertShown(view)
        assertEquals(PORTRAIT_VERTICAL_SCALE, verticalScale(view))
    }

    @Test
    fun showVideoSize_beforeTheFirstFrame_staysHiddenUntilTheFirstFrame() = runOnMainThread {
        val view = createLaidOutView()

        view.showVideoSize(PORTRAIT_VIDEO_SIZE)
        assertHidden(view)

        view.showFirstFrame()
        assertShown(view)
    }

    @Test
    fun showFirstFrame_beforeTheLayout_staysHiddenUntilTheViewHasASize() = runOnMainThread {
        val view = createView()

        view.showVideoSize(PORTRAIT_VIDEO_SIZE)
        view.showFirstFrame()
        assertHidden(view)

        view.layout(0, 0, VIEW_EDGE, VIEW_EDGE)
        assertShown(view)
        assertEquals(PORTRAIT_VERTICAL_SCALE, verticalScale(view))
    }

    @Test
    fun layout_withANewSizeAfterTheFirstFrame_updatesTheCropWithoutReportingAgain() = runOnMainThread {
        val view = createLaidOutView()
        view.showVideoSize(PORTRAIT_VIDEO_SIZE)
        view.showFirstFrame()

        view.layout(0, 0, VIEW_EDGE, 2 * VIEW_EDGE)

        assertShown(view)
        assertEquals(1f, verticalScale(view))
    }

    @Test
    fun prepareForNewVideo_afterAShownVideo_hidesThePictureUntilTheNewCropIsSet() = runOnMainThread {
        val view = createLaidOutView()
        view.showVideoSize(PORTRAIT_VIDEO_SIZE)
        view.showFirstFrame()
        firstFrameShownCount = 0

        view.prepareForNewVideo()
        assertHidden(view)

        view.showFirstFrame()
        assertHidden(view)

        view.showVideoSize(SQUARE_VIDEO_SIZE)
        assertShown(view)
        assertEquals(1f, verticalScale(view))
    }

    @Test
    fun prepareForNewVideo_withAFirstFrameStillWaiting_forgetsThatFrame() = runOnMainThread {
        val view = createLaidOutView()
        view.showFirstFrame()

        view.prepareForNewVideo()
        view.showVideoSize(PORTRAIT_VIDEO_SIZE)

        assertHidden(view)
    }

    private fun runOnMainThread(block: () -> Unit) =
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    private fun createView() = CoverTextureView(
        context = InstrumentationRegistry.getInstrumentation().targetContext,
        onFirstFrameShown = { firstFrameShownCount++ },
    )

    private fun createLaidOutView() = createView().apply { layout(0, 0, VIEW_EDGE, VIEW_EDGE) }

    private fun assertHidden(view: CoverTextureView) {
        assertEquals(0f, view.alpha)
        assertEquals(0, firstFrameShownCount)
    }

    private fun assertShown(view: CoverTextureView) {
        assertEquals(1f, view.alpha)
        assertEquals(1, firstFrameShownCount)
    }

    private fun verticalScale(view: CoverTextureView): Float {
        val matrixValues = FloatArray(MATRIX_VALUE_COUNT)
        view.getTransform(null).getValues(matrixValues)
        return matrixValues[Matrix.MSCALE_Y]
    }

    private companion object {
        const val VIEW_EDGE = 200
        const val PORTRAIT_VERTICAL_SCALE = 2f
        const val MATRIX_VALUE_COUNT = 9
        val PORTRAIT_VIDEO_SIZE = VideoSize(360, 720)
        val SQUARE_VIDEO_SIZE = VideoSize(512, 512)
    }
}
