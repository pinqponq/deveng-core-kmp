package core.platerecognition

import core.platerecognition.engine.PlateRecognitionEngines
import core.platerecognition.fake.FakePlateDetectorEngine
import core.platerecognition.fake.FakePlateOcrEngine
import core.platerecognition.fake.fakeCameraFrame
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.nanodet.model.PlateDetectionResult
import core.platerecognition.ocr.model.FastPlateOcrResult
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlateRecognitionAnalyzerTest {
    @Test
    fun analyze_withTwoMatchingReadsOfThree_returnsThePlateAndStopsAnalyzing() {
        val detector = FakePlateDetectorEngine(detection = ACCEPTABLE_DETECTION)
        val ocr = FakePlateOcrEngine(
            results = listOf(read(FIRST_PLATE, 0.95f), read(SECOND_PLATE, 0.93f), read(FIRST_PLATE, 0.97f)),
        )

        val analyzer = startedAnalyzer(detector = detector, ocr = ocr)

        assertNull(analyzer.analyzeFrame())
        assertNull(analyzer.analyzeFrame())
        val result = analyzer.analyzeFrame()
        assertNull(analyzer.analyzeFrame())

        assertEquals(FIRST_PLATE, result?.plate)
        assertEquals(0.96f, result?.confidence ?: 0f, absoluteTolerance = 0.0001f)
        assertEquals(3, detector.detectCount)
        assertEquals(3, ocr.recognizeCount)
    }

    @Test
    fun analyze_withoutLockAfterSuccessfulRead_returnsThePlateAgainAfterNewReads() {
        val analyzer = startedAnalyzer(
            ocr = FakePlateOcrEngine(results = List(size = 6) { read(FIRST_PLATE) }),
            config = PlateRecognitionConfig(lockAfterSuccessfulRead = false),
        )

        val plates = List(size = 6) { analyzer.analyzeFrame()?.plate }

        assertEquals(listOf(null, null, FIRST_PLATE, null, null, FIRST_PLATE), plates)
    }

    @Test
    fun analyze_withLowDetectionConfidence_doesNotReadThePlate() {
        val ocr = FakePlateOcrEngine(results = listOf(read(FIRST_PLATE)))
        val analyzer = startedAnalyzer(
            detector = FakePlateDetectorEngine(detection = ACCEPTABLE_DETECTION.copy(confidence = 0.40f)),
            ocr = ocr,
        )

        assertNull(analyzer.analyzeFrame())
        assertEquals(0, ocr.recognizeCount)
    }

    @Test
    fun analyze_withAPortraitFrame_measuresThePlateAsItIsRead() {
        val readablePlate = PlateBoundingBox(left = 100f, top = 100f, right = 124f, bottom = 219f)
        val narrowNoise = PlateBoundingBox(left = 100f, top = 100f, right = 134f, bottom = 109f)

        listOf(90, 270).forEach { rotationDegrees ->
            assertEquals(1, countReads(boundingBox = readablePlate, rotationDegrees = rotationDegrees))
            assertEquals(0, countReads(boundingBox = narrowNoise, rotationDegrees = rotationDegrees))
        }

        assertEquals(0, countReads(boundingBox = readablePlate, rotationDegrees = 0))
        assertEquals(1, countReads(boundingBox = narrowNoise, rotationDegrees = 180))
    }

    @Test
    fun analyze_afterStopAndStart_forgetsTheEarlierReads() {
        val analyzer = startedAnalyzer(ocr = FakePlateOcrEngine(results = List(size = 4) { read(FIRST_PLATE) }))
        assertNull(analyzer.analyzeFrame())

        analyzer.stop()
        analyzer.start()

        assertNull(analyzer.analyzeFrame())
        assertNull(analyzer.analyzeFrame())
        assertEquals(FIRST_PLATE, analyzer.analyzeFrame()?.plate)
    }

    @Test
    fun analyze_whenStoppedDuringARead_dropsTheRead() {
        lateinit var analyzer: PlateRecognitionAnalyzer
        analyzer = startedAnalyzer(
            ocr = FakePlateOcrEngine(results = listOf(read(FIRST_PLATE)), onRecognize = { analyzer.stop() }),
            config = PlateRecognitionConfig(requiredMatchingReads = 1, validationWindowSize = 1),
        )

        assertNull(analyzer.analyzeFrame())
    }

    @Test
    fun close_withSharedModels_closesOnlyItsOwnModelResource() {
        val detector = FakePlateDetectorEngine()
        val ocr = FakePlateOcrEngine()
        var releaseCount = 0
        val analyzer = PlateRecognitionAnalyzer(
            engines = PlateRecognitionEngines(detector = detector, ocr = ocr),
            config = PlateRecognitionConfig(),
            modelResource = AutoCloseable { releaseCount++ },
        )

        analyzer.close()
        analyzer.close()

        assertEquals(1, releaseCount)
        assertEquals(0, detector.closeCount)
        assertEquals(0, ocr.closeCount)
    }

    @Test
    fun close_withItsOwnModels_closesThem() {
        val detector = FakePlateDetectorEngine()
        val ocr = FakePlateOcrEngine()

        startedAnalyzer(detector = detector, ocr = ocr).close()

        assertEquals(1, detector.closeCount)
        assertEquals(1, ocr.closeCount)
    }

    private fun countReads(boundingBox: PlateBoundingBox, rotationDegrees: Int): Int {
        val ocr = FakePlateOcrEngine(results = listOf(read(FIRST_PLATE)))
        val analyzer = startedAnalyzer(
            detector = FakePlateDetectorEngine(detection = ACCEPTABLE_DETECTION.copy(boundingBox = boundingBox)),
            ocr = ocr,
        )

        runBlocking { analyzer.analyze(fakeCameraFrame(rotationDegrees = rotationDegrees)) }
        return ocr.recognizeCount
    }

    private fun startedAnalyzer(
        detector: FakePlateDetectorEngine = FakePlateDetectorEngine(detection = ACCEPTABLE_DETECTION),
        ocr: FakePlateOcrEngine,
        config: PlateRecognitionConfig = PlateRecognitionConfig(),
    ): PlateRecognitionAnalyzer {
        val analyzer = PlateRecognitionAnalyzer(
            engines = PlateRecognitionEngines(detector = detector, ocr = ocr),
            config = config,
        )

        analyzer.start()
        return analyzer
    }

    private fun PlateRecognitionAnalyzer.analyzeFrame(): PlateRecognitionResult? =
        runBlocking { analyze(fakeCameraFrame()) }

    private fun read(plateText: String, confidence: Float = 0.95f) =
        FastPlateOcrResult(plateText = plateText, confidence = confidence)

    private companion object {
        const val FIRST_PLATE = "34ABC123"
        const val SECOND_PLATE = "34ABC124"
        val ACCEPTABLE_DETECTION = PlateDetectionResult(
            boundingBox = PlateBoundingBox(left = 10f, top = 10f, right = 100f, bottom = 40f),
            confidence = 0.90f,
        )
    }
}
