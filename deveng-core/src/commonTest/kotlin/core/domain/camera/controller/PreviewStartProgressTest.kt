package core.domain.camera.controller

import core.domain.camera.enums.CameraSessionConfiguration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class PreviewStartProgressTest {

    private val progress = PreviewStartProgress(blackDurationLimit = LIMIT)

    @Test
    fun addBlackDuration_overSeveralVisits_reachesTheLimit() {
        progress.addBlackDuration(BACK, 2.seconds)
        assertEquals(3.seconds, progress.remainingBlackDuration(BACK))
        assertFalse(progress.isBlackDurationLimitReached(BACK))

        progress.addBlackDuration(BACK, 3.seconds)

        assertTrue(progress.isBlackDurationLimitReached(BACK))
    }

    @Test
    fun remainingBlackDuration_afterTheLimit_stillGivesTheCameraTimeToOpen() {
        progress.addBlackDuration(BACK, LIMIT * 2)

        assertEquals(2.seconds, progress.remainingBlackDuration(BACK))
    }

    @Test
    fun onPictureShown_afterABlackVisit_forgetsItsBlackDuration() {
        progress.addBlackDuration(BACK, 4.seconds)

        progress.onPictureShown(BACK)

        assertEquals(LIMIT, progress.remainingBlackDuration(BACK))
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    @Test
    fun moveToNextConfiguration_withAVendorExtension_leavesOutOnlyTheExtensionFirst() {
        progress.addBlackDuration(BACK, LIMIT)

        assertEquals(
            CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION,
            progress.moveToNextConfiguration(hadVendorExtension = true),
        )
        assertEquals(LIMIT, progress.remainingBlackDuration(BACK))
        assertEquals(CameraSessionConfiguration.BASIC, progress.moveToNextConfiguration(hadVendorExtension = false))
    }

    @Test
    fun moveToNextConfiguration_withoutAVendorExtension_movesStraightToBasic() {
        assertEquals(CameraSessionConfiguration.BASIC, progress.moveToNextConfiguration(hadVendorExtension = false))
    }

    @Test
    fun moveToNextConfiguration_fromBasic_returnsNullAndStaysBasic() {
        progress.startFrom(CameraSessionConfiguration.BASIC)

        assertNull(progress.moveToNextConfiguration(hadVendorExtension = false))
        assertEquals(CameraSessionConfiguration.BASIC, progress.configuration)
    }

    @Test
    fun startFrom_withAnEarlierConfiguration_keepsTheLaterOne() {
        progress.startFrom(CameraSessionConfiguration.BASIC)

        progress.startFrom(CameraSessionConfiguration.FULL)

        assertEquals(CameraSessionConfiguration.BASIC, progress.configuration)
    }

    @Test
    fun onPictureShown_onAnotherView_keepsTheBlackDuration() {
        progress.addBlackDuration(FRONT, 4.seconds)

        progress.onPictureShown(BACK)
        progress.addBlackDuration(FRONT, 1.seconds)

        assertTrue(progress.isBlackDurationLimitReached(FRONT))
        assertFalse(progress.isBlackDurationLimitReached(BACK))
    }

    private companion object {
        const val BACK = "BACK"
        const val FRONT = "FRONT"
        val LIMIT = 5.seconds
    }
}
