package core.domain.camera.compose

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class FirstPictureGateTest {

    private val timeSource = TestTimeSource()
    private val gate = FirstPictureGate(timeSource = timeSource)

    @Test
    fun isPictureVisible_previewNotStarted_isFalse() {
        assertFalse(gate.isPictureVisible(isPreviewing = false, isAdjustingExposure = false))
    }

    @Test
    fun isPictureVisible_previewJustStarted_isFalse() {
        assertFalse(gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = false))
    }

    @Test
    fun isPictureVisible_exposureSettledAfterTheStartDelay_isTrue() {
        startPreview()
        timeSource += 150.milliseconds

        assertTrue(gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = false))
    }

    @Test
    fun isPictureVisible_exposureStillAdjusting_isFalse() {
        startPreview()
        timeSource += 599.milliseconds

        assertFalse(gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = true))
    }

    @Test
    fun isPictureVisible_exposureNeverSettles_isTrueAfterTheTimeout() {
        startPreview()
        timeSource += 600.milliseconds

        assertTrue(gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = true))
    }

    @Test
    fun isPictureVisible_lightChangesLater_staysTrue() {
        startPreview()
        timeSource += 150.milliseconds
        gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = false)

        assertTrue(gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = true))
    }

    @Test
    fun isPictureVisible_previewRestarts_waitsForTheExposureAgain() {
        startPreview()
        timeSource += 600.milliseconds
        gate.isPictureVisible(isPreviewing = false, isAdjustingExposure = false)

        assertFalse(gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = true))
    }

    private fun startPreview() {
        gate.isPictureVisible(isPreviewing = true, isAdjustingExposure = true)
    }
}
