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
    fun addBlackDuration_afterAShortVisit_leavesTheRestOfTheLimit() {
        progress.addBlackDuration(1.seconds)

        assertEquals(4.seconds, progress.remainingBlackDuration)
    }

    @Test
    fun remainingBlackDuration_afterTheLimit_stillGivesTheCameraTimeToOpen() {
        progress.addBlackDuration(LIMIT * 2)

        assertEquals(3.seconds, progress.remainingBlackDuration)
    }

    @Test
    fun openAgainWithTheSameConfiguration_isTrueOnlyOnceAndShortensTheNextWait() {
        assertTrue(progress.openAgainWithTheSameConfiguration())

        assertEquals(3.seconds, progress.remainingBlackDuration)
        assertFalse(progress.openAgainWithTheSameConfiguration())
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    @Test
    fun moveToNextConfiguration_afterTheSecondOpening_opensTheNextConfigurationTwiceToo() {
        progress.openAgainWithTheSameConfiguration()

        progress.moveToNextConfiguration(hadVendorExtension = true)

        assertEquals(LIMIT, progress.remainingBlackDuration)
        assertTrue(progress.openAgainWithTheSameConfiguration())
    }

    @Test
    fun onCameraError_afterTheSecondOpening_startsFromTheFullLimitAgain() {
        progress.openAgainWithTheSameConfiguration()

        progress.onCameraError()

        assertEquals(LIMIT, progress.remainingBlackDuration)
        assertTrue(progress.openAgainWithTheSameConfiguration())
    }

    @Test
    fun onLeft_afterTheSecondOpening_opensTheSameConfigurationAgainNextTime() {
        progress.openAgainWithTheSameConfiguration()

        progress.onLeft()

        assertEquals(3.seconds, progress.remainingBlackDuration)
        assertTrue(progress.openAgainWithTheSameConfiguration())
    }

    @Test
    fun onPictureShown_afterABlackVisit_forgetsItsBlackDuration() {
        progress.addBlackDuration(4.seconds)

        progress.onPictureShown()

        assertEquals(LIMIT, progress.remainingBlackDuration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    @Test
    fun moveToNextConfiguration_withAVendorExtension_leavesOutOnlyTheExtensionFirst() {
        progress.addBlackDuration(LIMIT)

        assertEquals(
            CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION,
            progress.moveToNextConfiguration(hadVendorExtension = true),
        )
        assertEquals(LIMIT, progress.remainingBlackDuration)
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
    fun moveToNextConfiguration_afterAPicture_neverChangesTheConfiguration() {
        progress.onPictureShown()
        progress.addBlackDuration(LIMIT * 10)

        assertFalse(progress.isOtherConfigurationLeft)
        assertNull(progress.moveToNextConfiguration(hadVendorExtension = true))
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    @Test
    fun moveToNextConfiguration_whenFullWorkedInAnEarlierRun_neverChangesTheConfiguration() {
        progress.startFrom(CameraSessionConfiguration.FULL)

        assertNull(progress.moveToNextConfiguration(hadVendorExtension = true))
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    private companion object {
        val LIMIT = 5.seconds
    }
}
