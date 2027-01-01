package core.presentation.component.videoplayer.fake

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import io.github.kdroidfilter.composemediaplayer.InitialPlayerState
import io.github.kdroidfilter.composemediaplayer.PreviewableVideoPlayerState
import io.github.kdroidfilter.composemediaplayer.VideoPlayerError
import io.github.kdroidfilter.composemediaplayer.VideoPlayerState

/** Ignores a pause while nothing plays, as the real players do. */
internal class FakeVideoPlayerState : VideoPlayerState by PreviewableVideoPlayerState() {
    val calls = mutableListOf<String>()
    val seekedPositions = mutableListOf<Float>()

    override var hasMedia by mutableStateOf(false)
    override var isLoading by mutableStateOf(true)
    override var isPlaying by mutableStateOf(false)
    override var error by mutableStateOf<VideoPlayerError?>(null)
    override var currentTime by mutableStateOf(0.0)
    override var duration by mutableStateOf(0.0)
    override var volume by mutableStateOf(1f)
    override var loop by mutableStateOf(false)
    override var sliderPos by mutableStateOf(0f)
    override var onRestart: (() -> Unit)? = null

    var volumeSeenByPlayerThreadOnOpen: Float? = null
        private set
    var isDisposed = false
        private set

    override fun openUri(uri: String, initializeplayerState: InitialPlayerState) {
        volumeSeenByPlayerThreadOnOpen = Snapshot.global { volume }
    }

    override fun dispose() {
        isDisposed = true
    }

    override fun play() {
        calls += PLAY
        isPlaying = true
    }

    override fun pause() {
        if (!isPlaying) return
        calls += PAUSE
        isPlaying = false
    }

    override fun seekTo(value: Float) {
        seekedPositions += value
    }

    fun showFirstFrame(durationSeconds: Double = DEFAULT_DURATION_SECONDS) {
        duration = durationSeconds
        isPlaying = true
        hasMedia = true
        isLoading = false
        moveTo(seconds = FIRST_FRAME_SECONDS)
    }

    fun moveTo(seconds: Double) {
        currentTime = seconds
        sliderPos = (seconds / duration * POSITION_RANGE).toFloat()
    }

    fun reachEnd() {
        if (loop) {
            moveTo(seconds = 0.0)
            onRestart?.invoke()
        } else {
            moveTo(seconds = duration)
            isPlaying = false
        }
    }

    companion object {
        const val DEFAULT_DURATION_SECONDS = 8.0
        const val FIRST_FRAME_SECONDS = 0.04
        private const val POSITION_RANGE = 1000.0
        const val PLAY = "play"
        const val PAUSE = "pause"
    }
}
