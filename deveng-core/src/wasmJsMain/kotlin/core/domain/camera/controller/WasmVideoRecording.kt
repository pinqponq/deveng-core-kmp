@file:OptIn(ExperimentalWasmJsInterop::class)

package core.domain.camera.controller

import core.domain.camera.video.VideoCaptureResult
import kotlin.coroutines.resume
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import org.w3c.dom.url.URL

/** One recording with the browser's `MediaRecorder`. It owns the microphone, which it closes when it ends. */
internal class WasmVideoRecording private constructor(
    private val recorder: JsAny,
    private val microphoneStream: JsAny?,
) {
    /** Completes when the browser writes the recording. */
    val recordingStart = CompletableDeferred<Unit>()
    private var recordedBeforePause = Duration.ZERO
    private var runningSince: TimeMark? = null

    init {
        onMediaRecorderStarted(recorder) {
            runningSince = TimeSource.Monotonic.markNow()
            recordingStart.complete(Unit)
        }
    }

    suspend fun stop(): VideoCaptureResult {
        val duration = recordedDuration()
        return suspendCancellableCoroutine { continuation ->
            stopMediaRecorder(
                recorder = recorder,
                onStopped = { address ->
                    closeMicrophone()
                    val result = address?.let { VideoCaptureResult.Success(it, duration.inWholeMilliseconds) }
                        ?: VideoCaptureResult.Error(IllegalStateException("The browser recorded no data."))
                    if (continuation.isActive) continuation.resume(result) else address?.let(URL::revokeObjectURL)
                },
            )
        }
    }

    fun discard() {
        discardMediaRecorder(recorder)
        closeMicrophone()
    }

    fun pause() {
        recordedBeforePause = recordedDuration()
        runningSince = null
        pauseMediaRecorder(recorder)
    }

    fun resume() {
        if (runningSince == null) runningSince = TimeSource.Monotonic.markNow()
        resumeMediaRecorder(recorder)
    }

    private fun recordedDuration(): Duration = recordedBeforePause + (runningSince?.elapsedNow() ?: Duration.ZERO)

    private fun closeMicrophone() {
        microphoneStream?.let(::wasmStopAllTracks)
    }

    companion object {
        fun start(cameraStream: JsAny, microphoneStream: JsAny?, videoBitsPerSecond: Int): WasmVideoRecording = try {
            WasmVideoRecording(
                recorder = startMediaRecorder(cameraStream, microphoneStream, videoBitsPerSecond),
                microphoneStream = microphoneStream,
            )
        } catch (error: Throwable) {
            microphoneStream?.let(::wasmStopAllTracks)
            throw IllegalStateException("The browser cannot record this camera.", error)
        }
    }
}

// VP9 is asked for first: Chrome loses the color information of a camera picture in VP8, so the video looks darker.
private fun startMediaRecorder(cameraStream: JsAny, microphoneStream: JsAny?, videoBitsPerSecond: Int): JsAny = js(
    """
{
    const tracks = cameraStream.getVideoTracks().concat(microphoneStream ? microphoneStream.getAudioTracks() : []);
    const types = ['video/webm;codecs=vp9,opus', 'video/webm', 'video/mp4'];
    const mimeType = types.find((type) => MediaRecorder.isTypeSupported(type));
    const options = { videoBitsPerSecond: videoBitsPerSecond };
    if (mimeType) options.mimeType = mimeType;
    const recorder = new MediaRecorder(new MediaStream(tracks), options);
    recorder.devengChunks = [];
    recorder.ondataavailable = (event) => { if (event.data.size > 0) recorder.devengChunks.push(event.data); };
    recorder.start();
    return recorder;
}
"""
)

// The recorder's start event comes later than the call of start(), so the listener is never too late.
private fun onMediaRecorderStarted(recorder: JsAny, onStarted: () -> Unit): Unit = js("{ recorder.onstart = () => onStarted(); }")

// The browser stops the recorder itself when the camera is unplugged or its permission is withdrawn. The recorded
// data is complete then, so it is used as it is.
private fun stopMediaRecorder(recorder: JsAny, onStopped: (String?) -> Unit): Unit = js(
    """
{
    const finish = () => {
        const chunks = recorder.devengChunks;
        onStopped(chunks.length > 0 ? URL.createObjectURL(new Blob(chunks, { type: recorder.mimeType })) : null);
    };
    if (recorder.state === 'inactive') {
        finish();
    } else {
        recorder.onstop = finish;
        recorder.stop();
    }
}
"""
)

private fun discardMediaRecorder(recorder: JsAny): Unit = js(
    "{ recorder.ondataavailable = null; if (recorder.state !== 'inactive') recorder.stop(); }"
)

private fun pauseMediaRecorder(recorder: JsAny): Unit = js("{ if (recorder.state === 'recording') recorder.pause(); }")

private fun resumeMediaRecorder(recorder: JsAny): Unit = js("{ if (recorder.state === 'paused') recorder.resume(); }")
