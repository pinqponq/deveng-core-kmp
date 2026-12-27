package core.domain.camera.controller

import core.domain.camera.enums.CameraSessionConfiguration
import core.domain.camera.enums.FlashMode
import core.domain.camera.enums.QualityPrioritization
import core.domain.camera.enums.StillCaptureMode
import kotlin.test.Test
import kotlin.test.assertEquals

class StillCaptureModeResolverTest {

    @Test
    fun resolveStillCaptureMode_withSpeedOrBalancedAndFlashOff_returnsZeroShutterLag() {
        assertEquals(
            StillCaptureMode.ZERO_SHUTTER_LAG,
            resolveStillCaptureMode(null, QualityPrioritization.SPEED, FlashMode.OFF),
        )
        assertEquals(
            StillCaptureMode.ZERO_SHUTTER_LAG,
            resolveStillCaptureMode(null, QualityPrioritization.BALANCED, FlashMode.OFF),
        )
    }

    @Test
    fun resolveStillCaptureMode_withSpeedOrBalancedAndFlashOnOrAuto_returnsMinimizeLatency() {
        assertEquals(
            StillCaptureMode.MINIMIZE_LATENCY,
            resolveStillCaptureMode(null, QualityPrioritization.SPEED, FlashMode.ON),
        )
        assertEquals(
            StillCaptureMode.MINIMIZE_LATENCY,
            resolveStillCaptureMode(null, QualityPrioritization.BALANCED, FlashMode.AUTO),
        )
    }

    @Test
    fun resolveStillCaptureMode_withQualityOrNone_returnsMaximizeQuality() {
        assertEquals(
            StillCaptureMode.MAXIMIZE_QUALITY,
            resolveStillCaptureMode(null, QualityPrioritization.QUALITY, FlashMode.OFF),
        )
        assertEquals(
            StillCaptureMode.MAXIMIZE_QUALITY,
            resolveStillCaptureMode(null, QualityPrioritization.NONE, FlashMode.OFF),
        )
    }

    @Test
    fun resolveStillCaptureMode_withOverride_returnsTheOverride() {
        assertEquals(
            StillCaptureMode.MINIMIZE_LATENCY,
            resolveStillCaptureMode(StillCaptureMode.MINIMIZE_LATENCY, QualityPrioritization.SPEED, FlashMode.OFF),
        )
        assertEquals(
            StillCaptureMode.ZERO_SHUTTER_LAG,
            resolveStillCaptureMode(StillCaptureMode.ZERO_SHUTTER_LAG, QualityPrioritization.QUALITY, FlashMode.ON),
        )
    }

    @Test
    fun supportedBy_withTheBasicConfiguration_replacesOnlyZeroShutterLag() {
        val supportedModes = StillCaptureMode.entries.associateWith { mode ->
            mode.supportedBy(CameraSessionConfiguration.BASIC)
        }

        assertEquals(StillCaptureMode.MINIMIZE_LATENCY, supportedModes[StillCaptureMode.ZERO_SHUTTER_LAG])
        assertEquals(StillCaptureMode.MINIMIZE_LATENCY, supportedModes[StillCaptureMode.MINIMIZE_LATENCY])
        assertEquals(StillCaptureMode.MAXIMIZE_QUALITY, supportedModes[StillCaptureMode.MAXIMIZE_QUALITY])
    }

    @Test
    fun supportedBy_withTheOtherConfigurations_keepsZeroShutterLag() {
        listOf(CameraSessionConfiguration.FULL, CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION).forEach { configuration ->
            assertEquals(
                StillCaptureMode.ZERO_SHUTTER_LAG,
                StillCaptureMode.ZERO_SHUTTER_LAG.supportedBy(configuration),
            )
        }
    }
}
