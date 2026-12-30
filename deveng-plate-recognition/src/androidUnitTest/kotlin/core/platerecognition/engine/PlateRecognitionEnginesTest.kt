package core.platerecognition.engine

import core.platerecognition.fake.FakePlateDetectorEngine
import core.platerecognition.fake.FakePlateOcrEngine
import core.platerecognition.fake.awaitBlockedOrFinished
import core.platerecognition.fake.fakeCameraFrame
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.ocr.region.OcrBoundingBoxPadding
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val TIMEOUT_SECONDS = 5L

class PlateRecognitionEnginesTest {
    @Test
    fun close_whileDetectionRuns_waitsUntilTheDetectionHasFinished() {
        val detectionStarted = CountDownLatch(1)
        val finishDetection = CountDownLatch(1)
        val detector = FakePlateDetectorEngine(
            onDetect = {
                detectionStarted.countDown()
                finishDetection.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            },
        )

        val engines = PlateRecognitionEngines(detector = detector, ocr = FakePlateOcrEngine())
        val detection = thread { engines.detect(fakeCameraFrame()) }
        assertTrue(detectionStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

        val closing = thread { engines.close() }
        awaitBlockedOrFinished(closing)
        val closeCountDuringDetection = detector.closeCount
        finishDetection.countDown()
        detection.join()
        closing.join()

        assertEquals(0, closeCountDuringDetection)
        assertEquals(1, detector.closeCount)
    }

    @Test
    fun detectAndRecognize_afterClose_returnNullWithoutUsingTheModels() {
        val detector = FakePlateDetectorEngine()
        val ocr = FakePlateOcrEngine()
        val engines = PlateRecognitionEngines(detector = detector, ocr = ocr)

        engines.close()

        assertNull(engines.detect(fakeCameraFrame()))
        assertNull(engines.recognize(fakeCameraFrame(), PlateBoundingBox(0f, 0f, 1f, 1f), OcrBoundingBoxPadding()))
        assertEquals(0, detector.detectCount)
        assertEquals(0, ocr.recognizeCount)
    }

    @Test
    fun close_calledTwice_closesEachModelOnce() {
        val detector = FakePlateDetectorEngine()
        val ocr = FakePlateOcrEngine()
        val engines = PlateRecognitionEngines(detector = detector, ocr = ocr)

        engines.close()
        engines.close()

        assertEquals(1, detector.closeCount)
        assertEquals(1, ocr.closeCount)
    }
}
