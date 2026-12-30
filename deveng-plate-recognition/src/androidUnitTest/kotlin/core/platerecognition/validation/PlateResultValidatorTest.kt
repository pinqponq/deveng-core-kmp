package core.platerecognition.validation

import core.platerecognition.PlateRecognitionResult
import core.platerecognition.ocr.model.FastPlateOcrResult
import core.platerecognition.ocr.region.CapturedCameraFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlateResultValidatorTest {
    @Test
    fun validate_withTwoMatchingReadsOfThree_returnsThePlateOnce() {
        val validator = validator()

        assertNull(validator.validate(read("34ABC123", 0.95f)))
        assertNull(validator.validate(read("34ABC124", 0.90f)))
        val result = validator.validate(read("34ABC123", 0.97f))

        assertEquals("34ABC123", result?.plate)
        assertEquals(0.96f, result?.confidence ?: 0f, absoluteTolerance = 0.0001f)
        assertNull(validator.validate(read("34ABC123", 0.95f)))
    }

    @Test
    fun validate_withoutConsensusInTheFirstWindow_dropsTheOldestRead() {
        val validator = validator()

        assertNull(validator.validate(read("34ABC123", 0.91f)))
        assertNull(validator.validate(read("34ABC124", 0.92f)))
        assertNull(validator.validate(read("34ABC125", 0.93f)))
        assertEquals(
            PlateRecognitionResult(
                plate = "34ABC124",
                confidence = 0.93f,
            ),
            validator.validate(read("34ABC124", 0.94f)),
        )
    }

    @Test
    fun validate_withALowConfidenceRead_ignoresIt() {
        val validator = validator()

        assertNull(validator.validate(read("34ABC123", 0.95f)))
        assertNull(validator.validate(read("34ABC124", 0.93f)))
        assertNull(validator.validate(read("99LOW999", 0.72f)))
        assertEquals(
            "34ABC123",
            validator.validate(read("34ABC123", 0.97f))?.plate,
        )
    }

    @Test
    fun validate_withABlankOrNotANumberRead_ignoresIt() {
        val validator = validator()

        assertNull(validator.validate(read("34ABC123", 0.95f)))
        assertNull(validator.validate(read("   ", 0.99f)))
        assertNull(validator.validate(read("34ABC123", Float.NaN)))
        assertNull(validator.validate(read("34ABC124", 0.93f)))
        assertEquals(
            "34ABC123",
            validator.validate(read("34ABC123", 0.97f))?.plate,
        )
    }

    @Test
    fun reset_afterAResult_acceptsTheNextPlate() {
        val validator = PlateResultValidator(
            requiredMatchingReads = 1,
            validationWindowSize = 1,
            confidenceThreshold = 0.90f,
        )

        assertEquals("34ABC123", validator.validate(read("34ABC123", 0.95f))?.plate)
        assertNull(validator.validate(read("35XYZ789", 0.95f)))

        validator.reset()

        assertEquals("35XYZ789", validator.validate(read("35XYZ789", 0.95f))?.plate)
    }

    @Test
    fun validate_withAWindowOfTwo_returnsThePlateAfterTwoMatchingReads() {
        val validator = PlateResultValidator(
            requiredMatchingReads = 2,
            validationWindowSize = 2,
            confidenceThreshold = 0.90f,
        )

        assertNull(validator.validate(read("34ABC123", 0.95f)))
        assertEquals("34ABC123", validator.validate(read("34ABC123", 0.97f))?.plate)
    }

    @Test
    fun validate_withDifferentConfidences_returnsTheFrameOfTheBestMatchingRead() {
        val validator = validator()
        val olderSupportingFrame = frame(timestampNanos = 10L)
        val newerSupportingFrame = frame(timestampNanos = 30L)

        assertNull(validator.validate(read("34ABC123", 0.95f, olderSupportingFrame)))
        assertNull(validator.validate(read("34ABC124", 0.99f, frame(timestampNanos = 20L))))
        val result = validator.validate(read("34ABC123", 0.97f, newerSupportingFrame))

        assertEquals(newerSupportingFrame, result?.fullFrame)
    }

    @Test
    fun validate_withEqualConfidences_returnsTheNewestFrame() {
        val validator = validator()
        val olderSupportingFrame = frame(timestampNanos = 10L)
        val newerSupportingFrame = frame(timestampNanos = 30L)

        assertNull(validator.validate(read("34ABC123", 0.97f, olderSupportingFrame)))
        assertNull(validator.validate(read("34ABC124", 0.99f, frame(timestampNanos = 20L))))
        val result = validator.validate(read("34ABC123", 0.97f, newerSupportingFrame))

        assertEquals(newerSupportingFrame, result?.fullFrame)
    }

    private fun validator(): PlateResultValidator = PlateResultValidator(
        requiredMatchingReads = 2,
        validationWindowSize = 3,
        confidenceThreshold = 0.90f,
    )

    private fun read(
        text: String,
        confidence: Float = 0.95f,
        fullFrame: CapturedCameraFrame? = null,
    ): FastPlateOcrResult = FastPlateOcrResult(
        plateText = text,
        confidence = confidence,
        fullFrame = fullFrame,
    )

    private fun frame(timestampNanos: Long): CapturedCameraFrame =
        CapturedCameraFrame(
            packedRgba = byteArrayOf(0, 0, 0, 0),
            sourceWidth = 1,
            sourceHeight = 1,
            rotationDegrees = 0,
            timestampNanos = timestampNanos,
        )
}
