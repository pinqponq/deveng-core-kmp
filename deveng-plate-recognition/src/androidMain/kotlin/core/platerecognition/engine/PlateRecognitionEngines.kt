package core.platerecognition.engine

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.PlateRecognitionConfig
import core.platerecognition.nanodet.NanoDetDetector
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.nanodet.model.PlateDetectionResult
import core.platerecognition.ocr.FastPlateOcr
import core.platerecognition.ocr.model.FastPlateOcrResult
import core.platerecognition.ocr.region.OcrBoundingBoxPadding
import java.io.File

/**
 * Owns the detector and OCR models.
 *
 * ONNX Runtime does not protect a session that is closed while it runs, and each model reuses one
 * input buffer. The locks therefore let [close] wait for a running inference and let each model
 * read one frame at a time. After [close], [detect] and [recognize] return null.
 */
internal class PlateRecognitionEngines(
    private val detector: PlateDetectorEngine,
    private val ocr: PlateOcrEngine,
) : AutoCloseable {
    private val detectorLock = Any()
    private val ocrLock = Any()
    private var isDetectorClosed = false
    private var isOcrClosed = false

    fun detect(frame: AndroidCameraFrame): PlateDetectionResult? = synchronized(detectorLock) {
        if (isDetectorClosed) null else detector.detect(frame)
    }

    fun recognize(
        frame: AndroidCameraFrame,
        boundingBox: PlateBoundingBox,
        padding: OcrBoundingBoxPadding,
    ): FastPlateOcrResult? = synchronized(ocrLock) {
        if (isOcrClosed) null else ocr.recognize(frame = frame, boundingBox = boundingBox, padding = padding)
    }

    fun warmUp() {
        synchronized(detectorLock) { if (!isDetectorClosed) detector.warmUp() }
        synchronized(ocrLock) { if (!isOcrClosed) ocr.warmUp() }
    }

    override fun close() {
        try {
            closeDetector()
        } finally {
            closeOcr()
        }
    }

    private fun closeDetector() {
        synchronized(detectorLock) {
            if (isDetectorClosed) return
            isDetectorClosed = true
            detector.close()
        }
    }

    private fun closeOcr() {
        synchronized(ocrLock) {
            if (isOcrClosed) return
            isOcrClosed = true
            ocr.close()
        }
    }

    companion object {
        fun open(
            detectorModelFile: File,
            ocrModelFile: File,
            config: PlateRecognitionConfig,
        ): PlateRecognitionEngines {
            val detector = NanoDetDetector.open(modelFile = detectorModelFile, config = config.detectorConfig)
            return try {
                PlateRecognitionEngines(
                    detector = detector,
                    ocr = FastPlateOcr.open(modelFile = ocrModelFile, config = config.ocrConfig),
                )
            } catch (error: Throwable) {
                detector.close()
                throw error
            }
        }
    }
}
