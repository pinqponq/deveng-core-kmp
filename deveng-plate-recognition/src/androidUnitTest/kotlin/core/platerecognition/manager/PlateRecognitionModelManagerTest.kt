package core.platerecognition.manager

import core.platerecognition.engine.PlateRecognitionEngines
import core.platerecognition.fake.FakePlateDetectorEngine
import core.platerecognition.fake.FakePlateOcrEngine
import core.platerecognition.fake.awaitBlockedOrFinished
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertIsNot
import kotlin.test.assertTrue

private const val TIMEOUT_SECONDS = 5L

class PlateRecognitionModelManagerTest {
    private val detectors = mutableListOf<FakePlateDetectorEngine>()

    @Test
    fun prepareModels_withModelFiles_endsReadyAfterWarmUp() = runTest {
        val statesDuringWarmUp = mutableListOf<PlateRecognitionPreparationState>()
        lateinit var manager: PlateRecognitionModelManager
        manager = createManager(onWarmUp = { statesDuringWarmUp += manager.state.value })

        manager.prepareModels(FIRST_SPEC)
        assertIs<PlateRecognitionPreparationState.Loading>(manager.state.value)
        runCurrent()

        assertEquals(listOf<PlateRecognitionPreparationState>(PlateRecognitionPreparationState.Warming), statesDuringWarmUp)
        assertTrue(manager.isModelsReady(FIRST_SPEC))
        manager.waitUntilReady()
    }

    @Test
    fun prepareModels_withTheReadySpec_keepsTheLoadedModels() = runTest {
        val manager = createManager()
        manager.prepareModels(FIRST_SPEC)
        runCurrent()

        manager.prepareModels(FIRST_SPEC)
        runCurrent()

        assertEquals(1, detectors.size)
        assertEquals(0, detectors.single().closeCount)
    }

    @Test
    fun prepareModels_withAnotherSpec_releasesTheOldModels() = runTest {
        val manager = createManager()
        manager.prepareModels(FIRST_SPEC)
        runCurrent()

        manager.prepareModels(SECOND_SPEC)
        runCurrent()

        assertTrue(manager.isModelsReady(SECOND_SPEC))
        assertEquals(listOf(1, 0), detectors.map { it.closeCount })
    }

    @Test
    fun prepareModels_withAnotherSpecWhileASessionIsOpen_failsAndKeepsTheModels() = runTest {
        val manager = createManager()
        manager.prepareModels(FIRST_SPEC)
        runCurrent()
        val session = manager.openSession()

        assertFailsWith<IllegalStateException> { manager.prepareModels(SECOND_SPEC) }
        assertTrue(manager.isModelsReady(FIRST_SPEC))
        session.close()
        manager.prepareModels(SECOND_SPEC)
        runCurrent()

        assertTrue(manager.isModelsReady(SECOND_SPEC))
    }

    @Test
    fun prepareModels_withAnotherSpecWhileLoading_fails() = runTest {
        val manager = createManager()
        manager.prepareModels(FIRST_SPEC)

        assertFailsWith<IllegalStateException> { manager.prepareModels(SECOND_SPEC) }
        runCurrent()

        assertTrue(manager.isModelsReady(FIRST_SPEC))
    }

    @Test
    fun prepareModels_afterAFailedWarmUp_releasesTheModelsAndCanBeRetried() = runTest {
        var warmUpError: IOException? = IOException("broken model")
        val manager = createManager(onWarmUp = { warmUpError?.let { throw it } })
        manager.prepareModels(FIRST_SPEC)
        runCurrent()

        assertIs<PlateRecognitionPreparationState.Failed>(manager.state.value)
        assertFailsWith<IOException> { manager.waitUntilReady() }
        assertEquals(1, detectors.single().closeCount)

        warmUpError = null
        manager.prepareModels(FIRST_SPEC)
        runCurrent()

        assertTrue(manager.isModelsReady(FIRST_SPEC))
    }

    @Test
    fun close_whileSomeoneWaits_failsTheWaitInsteadOfCancellingTheCaller() = runTest {
        val manager = createManager()
        manager.prepareModels(FIRST_SPEC)
        val waiting = async(start = CoroutineStart.UNDISPATCHED) {
            runCatching { manager.waitUntilReady() }.exceptionOrNull()
        }

        manager.close()

        val waitError = waiting.await()
        assertIs<IllegalStateException>(waitError)
        assertIsNot<CancellationException>(waitError)
    }

    @Test
    fun close_duringWarmUp_releasesTheModelsBeingLoaded() = runTest {
        lateinit var manager: PlateRecognitionModelManager
        manager = createManager(onWarmUp = { manager.close() })
        manager.prepareModels(FIRST_SPEC)
        runCurrent()

        assertIs<PlateRecognitionPreparationState.Closed>(manager.state.value)
        assertEquals(1, detectors.single().closeCount)
    }

    @Test
    fun close_onTwoThreadsDuringWarmUp_waitsOnBothUntilTheWarmUpHasFinished() {
        val warmUpStarted = CountDownLatch(1)
        val finishWarmUp = CountDownLatch(1)
        var isWarmUpFinished = false
        val executor = Executors.newSingleThreadExecutor()
        val manager = PlateRecognitionModelManager(
            dispatcher = executor.asCoroutineDispatcher(),
            openEngines = {
                PlateRecognitionEngines(
                    detector = FakePlateDetectorEngine(
                        onWarmUp = {
                            warmUpStarted.countDown()
                            finishWarmUp.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            isWarmUpFinished = true
                        },
                    ),
                    ocr = FakePlateOcrEngine(),
                )
            },
        )

        manager.prepareModels(FIRST_SPEC)
        assertTrue(warmUpStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

        val wasWarmUpFinishedAfterClose = CopyOnWriteArrayList<Boolean>()
        val closingThreads = List(size = 2) {
            thread {
                manager.close()
                wasWarmUpFinishedAfterClose += isWarmUpFinished
            }.also(::awaitBlockedOrFinished)
        }

        finishWarmUp.countDown()
        closingThreads.forEach { closingThread -> closingThread.join() }
        executor.shutdown()

        assertEquals(listOf(true, true), wasWarmUpFinishedAfterClose.toList())
    }

    @Test
    fun close_whileTheModelsOpen_releasesThemWithoutWarmUp() = runTest {
        var warmUpCount = 0
        val detector = FakePlateDetectorEngine(onWarmUp = { warmUpCount++ })
        lateinit var manager: PlateRecognitionModelManager
        manager = PlateRecognitionModelManager(
            dispatcher = StandardTestDispatcher(testScheduler),
            openEngines = {
                manager.close()
                PlateRecognitionEngines(detector = detector, ocr = FakePlateOcrEngine())
            },
        )

        manager.prepareModels(FIRST_SPEC)
        runCurrent()

        assertEquals(0, warmUpCount)
        assertEquals(1, detector.closeCount)
    }

    @Test
    fun openSession_beforeTheModelsAreReady_fails() = runTest {
        val manager = createManager()

        assertFailsWith<IllegalStateException> { manager.openSession() }
    }

    private fun TestScope.createManager(onWarmUp: () -> Unit = {}) = PlateRecognitionModelManager(
        dispatcher = StandardTestDispatcher(testScheduler),
        openEngines = {
            val detector = FakePlateDetectorEngine(onWarmUp = onWarmUp)
            detectors += detector
            PlateRecognitionEngines(detector = detector, ocr = FakePlateOcrEngine())
        },
    )

    private companion object {
        val FIRST_SPEC = PlateRecognitionModelSpec(detectorModelFile = File("detector.onnx"), ocrModelFile = File("ocr.onnx"))
        val SECOND_SPEC = FIRST_SPEC.copy(ocrModelFile = File("other-ocr.onnx"))
    }
}
