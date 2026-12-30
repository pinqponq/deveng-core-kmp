package core.platerecognition

import core.platerecognition.engine.PlateRecognitionEngines
import core.platerecognition.fake.FakePlateDetectorEngine
import core.platerecognition.fake.FakePlateOcrEngine
import core.platerecognition.fake.fakeCameraFrame
import core.platerecognition.manager.ModelSessionReleasePolicy
import core.platerecognition.manager.PlateRecognitionModelManager
import core.platerecognition.manager.PlateRecognitionModelSpec
import core.platerecognition.nanodet.NanoDetConfig
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.nanodet.model.PlateDetectionResult
import core.platerecognition.ocr.model.FastPlateOcrResult
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlateRecognitionRegistrationTest {
    @Test
    fun close_calledTwice_unregistersOnce() {
        var unregisterCount = 0
        val handle = ManagedPlateRecognitionHandle(unregister = { unregisterCount++ })

        handle.close()
        handle.close()

        assertEquals(1, unregisterCount)
    }

    @Test
    fun closeAndAwait_returnsAfterTheAnalyzerIsClosed() = runTest {
        lateinit var handle: ManagedPlateRecognitionHandle
        handle = ManagedPlateRecognitionHandle(unregister = { handle.markClosed() })

        handle.closeAndAwait()
    }

    @Test
    fun deliver_withCloseAfterDelivery_deliversTheResultBeforeClosing() {
        val events = mutableListOf<String>()
        val handle = ManagedPlateRecognitionHandle(unregister = { events += "unregister" })

        handle.deliver(result = RESULT, onPlateRecognized = { events += it.plate }, shouldCloseAfterDelivery = true)

        assertEquals(listOf(RESULT.plate, "unregister"), events)
    }

    @Test
    fun deliver_afterClose_dropsTheResult() {
        val plates = mutableListOf<String>()
        val handle = ManagedPlateRecognitionHandle(unregister = {})
        handle.close()

        handle.deliver(result = RESULT, onPlateRecognized = { plates += it.plate }, shouldCloseAfterDelivery = false)

        assertEquals(emptyList(), plates)
    }

    @Test
    fun reportError_afterClose_dropsTheError() {
        val errors = mutableListOf<Throwable>()
        val handle = ManagedPlateRecognitionHandle(unregister = {})
        handle.close()

        handle.reportError(error = IllegalStateException("late error"), onError = { errors += it })

        assertEquals(emptyList(), errors)
    }

    @Test
    fun createManagedAnalyzer_beforeTheModelsAreReady_fails() {
        PlateRecognitionModelManager().use { modelManager ->
            assertFailsWith<IllegalStateException> { createManagedPlateRecognitionAnalyzer(modelManager = modelManager) }
        }
    }

    @Test
    fun createManagedAnalyzer_withoutSettings_usesTheSettingsOfThePreparation() = runTest {
        val modelManager = createReadyManager(config = SINGLE_READ_CONFIG)
        val analyzer = createManagedPlateRecognitionAnalyzer(modelManager = modelManager)

        analyzer.start()

        assertEquals(RESULT.plate, analyzer.analyze(fakeCameraFrame())?.plate)
    }

    @Test
    fun createManagedAnalyzer_withItsOwnSettings_usesThem() = runTest {
        val modelManager = createReadyManager(config = PlateRecognitionConfig())
        val analyzer = createManagedPlateRecognitionAnalyzer(modelManager = modelManager, config = SINGLE_READ_CONFIG)

        analyzer.start()

        assertEquals(RESULT.plate, analyzer.analyze(fakeCameraFrame())?.plate)
    }

    @Test
    fun createManagedAnalyzer_withSettingsThatNeedAnotherModelSession_failsAndReleasesTheModels() = runTest {
        val modelManager = createReadyManager(config = PlateRecognitionConfig())
        val invalidConfigs = listOf(
            PlateRecognitionConfig(modelSessionReleasePolicy = ModelSessionReleasePolicy.AFTER_SUCCESS),
            PlateRecognitionConfig(detectorConfig = NanoDetConfig(xnnpackThreads = 1)),
        )

        invalidConfigs.forEach { config ->
            assertFailsWith<IllegalArgumentException> {
                createManagedPlateRecognitionAnalyzer(modelManager = modelManager, config = config)
            }
        }

        // Loading other models is refused while a session is open.
        modelManager.prepareModels(MODEL_SPEC.copy(ocrModelFile = File("other-ocr.onnx")))
    }

    private fun TestScope.createReadyManager(config: PlateRecognitionConfig): PlateRecognitionModelManager {
        val modelManager = PlateRecognitionModelManager(
            dispatcher = StandardTestDispatcher(testScheduler),
            openEngines = {
                PlateRecognitionEngines(
                    detector = FakePlateDetectorEngine(detection = LOW_CONFIDENCE_DETECTION),
                    ocr = FakePlateOcrEngine(results = listOf(FastPlateOcrResult(plateText = RESULT.plate, confidence = 0.95f))),
                )
            },
        )

        modelManager.prepareModels(MODEL_SPEC.copy(config = config))
        runCurrent()
        return modelManager
    }

    private companion object {
        val RESULT = PlateRecognitionResult(plate = "34ABC123", confidence = 0.95f)
        val MODEL_SPEC = PlateRecognitionModelSpec(detectorModelFile = File("detector.onnx"), ocrModelFile = File("ocr.onnx"))
        val SINGLE_READ_CONFIG = PlateRecognitionConfig(
            detectorConfig = NanoDetConfig(confidenceThreshold = 0.30f),
            requiredMatchingReads = 1,
            validationWindowSize = 1,
        )

        val LOW_CONFIDENCE_DETECTION = PlateDetectionResult(
            boundingBox = PlateBoundingBox(left = 10f, top = 10f, right = 100f, bottom = 40f),
            confidence = 0.40f,
        )
    }
}
