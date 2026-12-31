package core.domain.camera.controller

import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal class RecordingClock(private val timeSource: TimeSource = TimeSource.Monotonic) {
    private var elapsedBeforePause = Duration.ZERO
    private var runningSince: TimeMark? = timeSource.markNow()

    val isPaused: Boolean
        @Synchronized
        get() = runningSince == null

    val elapsed: Duration
        @Synchronized
        get() = elapsedBeforePause + (runningSince?.elapsedNow() ?: Duration.ZERO)

    @Synchronized
    fun pause() {
        elapsedBeforePause = elapsed
        runningSince = null
    }

    @Synchronized
    fun resume() {
        if (runningSince == null) runningSince = timeSource.markNow()
    }
}
