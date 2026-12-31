package core.presentation.component.mediaviewer.fake

import core.presentation.component.mediaviewer.VideoPlaybackControls
import core.presentation.component.mediaviewer.VideoPlaybackEvent

internal class FakeVideoPlaybackControls : VideoPlaybackControls {
    val calls = mutableListOf<String>()
    val seekedSeconds = mutableListOf<Float>()
    var eventListener: ((VideoPlaybackEvent) -> Unit)? = null

    override fun play() {
        calls += PLAY
    }

    override fun pause() {
        calls += PAUSE
    }

    override fun seekTo(seconds: Float) {
        seekedSeconds += seconds
    }

    override fun setOnEvent(onEvent: ((VideoPlaybackEvent) -> Unit)?) {
        eventListener = onEvent
    }

    fun send(event: VideoPlaybackEvent) {
        eventListener?.invoke(event)
    }

    companion object {
        const val PLAY = "play"
        const val PAUSE = "pause"
    }
}
