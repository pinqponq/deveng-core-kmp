package core.domain.camera.analysis

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import core.util.CustomLogger
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val NANOS_PER_MILLISECOND = 1_000_000L
private const val OUTCOME_RESULT = "result"
private const val OUTCOME_NO_RESULT = "no_result"
private const val OUTCOME_REJECTED = "rejected"

/**
 * Bridges the suspend-based analyzer contract to CameraX's callback-based analyzer API.
 *
 * The adapter runs one analysis at a time and drops the frames that arrive meanwhile.
 */
internal class CameraFrameAnalyzerAdapter<R>(
    private val analyzer: CameraFrameAnalyzer<R>,
    private val executor: Executor,
    private val onResult: (R) -> Unit,
    private val onError: (Throwable) -> Unit,
    private val analyzeEveryNthFrame: Int = 1,
    private val minAnalysisIntervalMs: Long = 0,
    private val diagnostics: FrameAnalysisDiagnostics? = null,
    private val onClosed: (() -> Unit)? = null,
    private val nanoTime: () -> Long = System::nanoTime,
) : ImageAnalysis.Analyzer {
    /** Held by the running analysis. Closing the analyzer takes it for good, so the two never overlap. */
    private val isAnalyzerInUse = AtomicBoolean(false)
    private val isStopped = AtomicBoolean(false)
    private val receivedFrameCount = AtomicLong(0)
    private val analysisCount = AtomicLong(0)
    private val droppedBusyCount = AtomicLong(0)
    private val skippedCadenceCount = AtomicLong(0)
    private val skippedIntervalCount = AtomicLong(0)
    private val lastAnalysisStartNanos = AtomicLong(0)

    init {
        require(analyzeEveryNthFrame > 0) { "analyzeEveryNthFrame must be positive." }
        require(minAnalysisIntervalMs >= 0) { "minAnalysisIntervalMs cannot be negative." }
    }

    fun start() {
        if (!isStopped.get()) analyzer.start()
    }

    fun stop() {
        if (isStopped.compareAndSet(false, true)) analyzer.stop()
    }

    /** Closes the analyzer now, or after the running analysis has finished. */
    fun close() {
        stop()
        closeAnalyzerIfUnused()
    }

    override fun analyze(imageProxy: ImageProxy) {
        if (isStopped.get()) {
            imageProxy.close()
            return
        }

        val frameSequence = receivedFrameCount.incrementAndGet()
        val startedNanos = nanoTime()
        if (!isFrameDue(frameSequence = frameSequence, startedNanos = startedNanos) || !reserveAnalyzer()) {
            imageProxy.close()
            return
        }

        val analysis = FrameAnalysis(
            frame = AndroidCameraFrame(imageProxy),
            sequence = analysisCount.incrementAndGet(),
            startedNanos = startedNanos,
        )

        val previousStartNanos = lastAnalysisStartNanos.getAndSet(startedNanos)
        reportStarted(analysis = analysis, frameSequence = frameSequence, previousStartNanos = previousStartNanos)
        submit(analysis)
    }

    private fun isFrameDue(frameSequence: Long, startedNanos: Long): Boolean {
        if ((frameSequence - 1L) % analyzeEveryNthFrame != 0L) {
            skippedCadenceCount.incrementAndGet()
            return false
        }

        val previousStartNanos = lastAnalysisStartNanos.get()
        val isTooEarly = previousStartNanos != 0L &&
            startedNanos - previousStartNanos < minAnalysisIntervalMs * NANOS_PER_MILLISECOND
        if (isTooEarly) skippedIntervalCount.incrementAndGet()

        return !isTooEarly
    }

    private fun reserveAnalyzer(): Boolean {
        val isReserved = isAnalyzerInUse.compareAndSet(false, true)
        if (!isReserved) droppedBusyCount.incrementAndGet()

        return isReserved
    }

    private fun submit(analysis: FrameAnalysis) {
        try {
            executor.execute { run(analysis) }
        } catch (error: RejectedExecutionException) {
            reportFinished(analysis = analysis, queueWaitNanos = 0, executionNanos = 0, outcome = OUTCOME_REJECTED)
            finish(analysis)
            reportError(error)
        }
    }

    private fun run(analysis: FrameAnalysis) {
        val executionStartedNanos = nanoTime()
        var outcome = OUTCOME_NO_RESULT
        try {
            outcome = deliverResult(analysis.frame)
        } catch (error: Exception) {
            outcome = "error:${error::class.simpleName}"
            reportError(error)
        } finally {
            reportFinished(
                analysis = analysis,
                queueWaitNanos = executionStartedNanos - analysis.startedNanos,
                executionNanos = nanoTime() - executionStartedNanos,
                outcome = outcome,
            )

            finish(analysis)
        }
    }

    /** Analyzes [frame], hands the result over and returns the outcome for the diagnostics. */
    private fun deliverResult(frame: AndroidCameraFrame): String {
        if (isStopped.get()) return OUTCOME_NO_RESULT

        val result = try {
            runBlocking { analyzer.analyze(frame) }
        } finally {
            frame.releaseAfterRead()
        }

        if (result == null || isStopped.get()) return OUTCOME_NO_RESULT

        onResult(result)
        return OUTCOME_RESULT
    }

    private fun finish(analysis: FrameAnalysis) {
        analysis.frame.releaseAfterRead()
        isAnalyzerInUse.set(false)
        if (isStopped.get()) closeAnalyzerIfUnused()
    }

    private fun closeAnalyzerIfUnused() {
        if (!isAnalyzerInUse.compareAndSet(false, true)) return

        try {
            analyzer.close()
        } finally {
            onClosed?.invoke()
        }
    }

    private fun reportError(error: Exception) {
        if (!isStopped.get()) onError(error)
    }

    private fun reportStarted(analysis: FrameAnalysis, frameSequence: Long, previousStartNanos: Long) {
        if (diagnostics == null) return

        val cameraTimestampNanos = analysis.frame.timestamp
        val event = FrameAnalysisStarted(
            analysisSequence = analysis.sequence,
            adapterFrameSequence = frameSequence,
            droppedBusySincePrevious = droppedBusyCount.getAndSet(0),
            skippedCadenceSincePrevious = skippedCadenceCount.getAndSet(0),
            skippedIntervalSincePrevious = skippedIntervalCount.getAndSet(0),
            startGapMs = previousStartNanos
                .takeIf { it != 0L }
                ?.let { (analysis.startedNanos - it) / NANOS_PER_MILLISECOND },
            cameraTimestampNanos = cameraTimestampNanos,
            callbackFrameAgeNanos = cameraTimestampNanos
                .takeIf { it > 0L && analysis.startedNanos >= it }
                ?.let { analysis.startedNanos - it },
        )

        logDiagnosticsFailure { diagnostics.onAnalysisStarted(event) }
    }

    private fun reportFinished(analysis: FrameAnalysis, queueWaitNanos: Long, executionNanos: Long, outcome: String) {
        if (diagnostics == null) return

        val event = FrameAnalysisFinished(
            analysisSequence = analysis.sequence,
            queueWaitNanos = queueWaitNanos,
            executionNanos = executionNanos,
            callbackToCloseNanos = nanoTime() - analysis.startedNanos,
            outcome = outcome,
        )

        logDiagnosticsFailure { diagnostics.onAnalysisFinished(event) }
    }

    /** A failing diagnostics call must not stop the analysis, because the frame would then never be closed. */
    private fun logDiagnosticsFailure(report: () -> Unit) {
        try {
            report()
        } catch (error: Exception) {
            CustomLogger.log("CameraK: frame analysis diagnostics failed. ${error.stackTraceToString()}")
        }
    }

    private class FrameAnalysis(
        val frame: AndroidCameraFrame,
        val sequence: Long,
        val startedNanos: Long,
    )
}
