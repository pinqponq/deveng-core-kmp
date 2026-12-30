package core.platerecognition

import core.platerecognition.manager.ModelSessionReleasePolicy
import core.platerecognition.nanodet.NanoDetConfig
import core.platerecognition.ocr.FastPlateOcrConfig
import kotlin.test.Test
import kotlin.test.assertFailsWith

class PlateRecognitionConfigTest {
    @Test
    fun create_withMoreMatchingReadsThanTheWindowHolds_fails() {
        assertFailsWith<IllegalArgumentException> {
            PlateRecognitionConfig(requiredMatchingReads = 4, validationWindowSize = 3)
        }
    }

    @Test
    fun create_withAnEmptyValidationWindow_fails() {
        assertFailsWith<IllegalArgumentException> {
            PlateRecognitionConfig(requiredMatchingReads = 0, validationWindowSize = 0)
        }
    }

    @Test
    fun create_withAutomaticReleaseForContinuousRecognition_fails() {
        assertFailsWith<IllegalArgumentException> {
            PlateRecognitionConfig(
                lockAfterSuccessfulRead = false,
                modelSessionReleasePolicy = ModelSessionReleasePolicy.AFTER_SUCCESS,
            )
        }
    }

    @Test
    fun create_withAnInfiniteSizeOrPadding_fails() {
        assertFailsWith<IllegalArgumentException> {
            PlateRecognitionConfig(minimumBoundingBoxWidthPx = Float.POSITIVE_INFINITY)
        }

        assertFailsWith<IllegalArgumentException> {
            PlateRecognitionConfig(boundingBoxPaddingHorizontalRatio = Float.POSITIVE_INFINITY)
        }
    }

    @Test
    fun create_withAModelSettingOutOfRange_fails() {
        assertFailsWith<IllegalArgumentException> { NanoDetConfig(confidenceThreshold = 1.5f) }
        assertFailsWith<IllegalArgumentException> { FastPlateOcrConfig(intraOperatorThreads = 0) }
    }
}
