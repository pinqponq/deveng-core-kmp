package core.domain.camera.analysis

import android.util.Log

/** Receives the timing of every analyzed frame. */
internal interface FrameAnalysisDiagnostics {
    fun onAnalysisStarted(event: FrameAnalysisStarted)
    fun onAnalysisFinished(event: FrameAnalysisFinished)
}

internal data class FrameAnalysisStarted(
    val analysisSequence: Long,
    val adapterFrameSequence: Long,
    val droppedBusySincePrevious: Long,
    val skippedCadenceSincePrevious: Long,
    val skippedIntervalSincePrevious: Long,
    val startGapMs: Long?,
    val cameraTimestampNanos: Long,
    val callbackFrameAgeNanos: Long?,
)

internal data class FrameAnalysisFinished(
    val analysisSequence: Long,
    val queueWaitNanos: Long,
    val executionNanos: Long,
    val callbackToCloseNanos: Long,
    val outcome: String,
)

internal class LogcatFrameAnalysisDiagnostics(
    private val tag: String,
) : FrameAnalysisDiagnostics {
    override fun onAnalysisStarted(event: FrameAnalysisStarted) {
        Log.d(
            tag,
            "FRAME_START analysis=${event.analysisSequence} " +
                "adapterFrame=${event.adapterFrameSequence} " +
                "droppedBusy=${event.droppedBusySincePrevious} " +
                "skippedCadence=${event.skippedCadenceSincePrevious} " +
                "skippedInterval=${event.skippedIntervalSincePrevious} " +
                "gapMs=${event.startGapMs ?: "first"} " +
                "cameraTimestampNs=${event.cameraTimestampNanos} " +
                "callbackFrameAgeNs=${event.callbackFrameAgeNanos ?: "unknown"}",
        )
    }

    override fun onAnalysisFinished(event: FrameAnalysisFinished) {
        Log.d(
            tag,
            "FRAME_DONE analysis=${event.analysisSequence} " +
                "queueWaitNs=${event.queueWaitNanos} " +
                "executionNs=${event.executionNanos} " +
                "callbackToCloseNs=${event.callbackToCloseNanos} outcome=${event.outcome}",
        )
    }
}
