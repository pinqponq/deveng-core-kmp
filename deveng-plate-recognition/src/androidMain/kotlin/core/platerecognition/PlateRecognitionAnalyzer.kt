package core.platerecognition

import core.domain.camera.analysis.AndroidCameraFrame
import core.domain.camera.analysis.CameraFrameAnalyzer
import core.platerecognition.engine.PlateRecognitionEngines
import core.platerecognition.nanodet.model.PlateDetectionResult
import core.platerecognition.ocr.model.FastPlateOcrResult
import core.platerecognition.ocr.region.OcrBoundingBoxPadding
import core.platerecognition.validation.PlateQualityGate
import core.platerecognition.validation.PlateResultValidator

/**
 * Finds a plate in an RGBA camera frame, reads it and returns it once enough reads agree.
 *
 * @param modelResource Closed together with the analyzer: [engines] themselves, or the session of a
 * model manager that keeps the models loaded.
 */
internal class PlateRecognitionAnalyzer(
    private val engines: PlateRecognitionEngines,
    private val config: PlateRecognitionConfig,
    private val modelResource: AutoCloseable = engines,
) : CameraFrameAnalyzer<PlateRecognitionResult> {
    private val qualityGate = PlateQualityGate(
        detectionConfidenceThreshold = config.detectorConfig.confidenceThreshold,
        minimumBoundingBoxWidthPx = config.minimumBoundingBoxWidthPx,
        minimumBoundingBoxHeightPx = config.minimumBoundingBoxHeightPx,
    )

    private val resultValidator = PlateResultValidator(
        requiredMatchingReads = config.requiredMatchingReads,
        validationWindowSize = config.validationWindowSize,
        confidenceThreshold = config.ocrConfig.confidenceThreshold,
    )

    private val ocrPadding = OcrBoundingBoxPadding(
        horizontalRatio = config.boundingBoxPaddingHorizontalRatio,
        verticalRatio = config.boundingBoxPaddingVerticalRatio,
    )

    private val scanLock = Any()
    private var scanNumber = 0
    private var isScanning = false
    private var isClosed = false

    /** Starts a new scan, which forgets the reads of the scan before. */
    override fun start() {
        synchronized(scanLock) {
            check(!isClosed) { "PlateRecognitionAnalyzer is already closed." }
            beginNewScan()
            isScanning = true
        }
    }

    override fun stop() {
        synchronized(scanLock) {
            beginNewScan()
            isScanning = false
        }
    }

    override suspend fun analyze(frame: AndroidCameraFrame): PlateRecognitionResult? {
        val currentScan = getActiveScanNumber() ?: return null
        val detection = detectAcceptablePlate(frame) ?: return null
        if (!isScanActive(currentScan)) return null

        return recognizePlate(frame = frame, detection = detection, currentScan = currentScan)
    }

    override fun close() {
        synchronized(scanLock) {
            if (isClosed) return
            isClosed = true
        }

        stop()
        modelResource.close()
    }

    private fun beginNewScan() {
        scanNumber++
        resultValidator.reset()
    }

    private fun getActiveScanNumber(): Int? = synchronized(scanLock) {
        scanNumber.takeIf { isScanning }
    }

    private fun isScanActive(currentScan: Int): Boolean = getActiveScanNumber() == currentScan

    private fun detectAcceptablePlate(frame: AndroidCameraFrame): PlateDetectionResult? =
        qualityGate.selectAcceptableDetection(
            detection = engines.detect(frame),
            frameWidth = frame.width,
            frameHeight = frame.height,
            rotationDegrees = frame.rotationDegrees,
        )

    private fun recognizePlate(
        frame: AndroidCameraFrame,
        detection: PlateDetectionResult,
        currentScan: Int,
    ): PlateRecognitionResult? {
        val ocrResult = engines.recognize(frame = frame, boundingBox = detection.boundingBox, padding = ocrPadding)
            ?: return null

        return validateConsensus(ocrResult = ocrResult, currentScan = currentScan)
    }

    private fun validateConsensus(
        ocrResult: FastPlateOcrResult,
        currentScan: Int,
    ): PlateRecognitionResult? = synchronized(scanLock) {
        if (!isScanActive(currentScan)) return null

        val validatedResult = resultValidator.validate(ocrResult) ?: return null
        if (config.lockAfterSuccessfulRead) isScanning = false else resultValidator.reset()
        validatedResult
    }
}
