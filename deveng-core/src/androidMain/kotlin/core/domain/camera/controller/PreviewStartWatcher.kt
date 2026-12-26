package core.domain.camera.controller

import android.util.Log
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraState
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.asFlow
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import core.domain.camera.enums.CameraSessionConfiguration
import core.domain.camera.result.CameraPreviewStartFailureReason
import core.domain.camera.result.CameraPreviewStartResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Notices a viewfinder that stays black after the camera was bound. CameraX throws nothing when the phone cannot start
 * the session, so without this the user looks at a black screen and no photo is ever answered.
 */
internal class PreviewStartWatcher(
    private val lifecycleOwner: LifecycleOwner,
    private val progress: PreviewStartProgress,
    private val session: Session,
    private val onResult: (CameraPreviewStartResult) -> Unit,
) {
    interface Session {
        val cameraInfo: CameraInfo?
        val canVendorExtensionBeTheCause: Boolean
        fun details(): Map<String, String>
        fun reopen()
    }

    private var watchJob: Job? = null
    private var isStartReported = false
    private var openWait: Wait? = null

    /** The black time of this camera visit, over every configuration it tried. */
    private var visitBlackDuration = Duration.ZERO

    fun watch(previewView: PreviewView) {
        endWatch(isLeaving = false)
        val watchedConfiguration = progress.configuration
        // The stream state of the session before can still say STREAMING for a moment.
        var isStaleStreamPossible = previewView.previewStreamState.value == PreviewView.StreamState.STREAMING
        watchJob = lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (progress.configuration != watchedConfiguration) {
                    session.reopen()
                    return@repeatOnLifecycle
                }
                awaitPicture(previewView, isStaleStreamPossible)
                isStaleStreamPossible = false
            }
        }
    }

    /** Reports a viewfinder that was still black. The caller may remove its listener right after this. */
    fun stop() = endWatch(isLeaving = true)

    private fun endWatch(isLeaving: Boolean) {
        openWait?.let { wait -> endUnansweredWait(wait = wait, isLeaving = isLeaving) }
        watchJob?.cancel()
        watchJob = null
    }

    fun onBindFailed(cause: Exception) {
        endWatch(isLeaving = false)
        reportNotStarted(reason = CameraPreviewStartFailureReason.BIND_FAILED, canConfigurationHelp = true, cause = cause)
    }

    private suspend fun awaitPicture(previewView: PreviewView, isStaleStreamPossible: Boolean) {
        val outcome = countingBlackDuration {
            withTimeoutOrNull(progress.remainingBlackDuration) {
                merge(pictures(previewView, isStaleStreamPossible), sessionErrors()).first()
            }
        }
        val isPictureShown = outcome == Outcome.Picture ||
            (outcome == null && previewView.previewStreamState.value == PreviewView.StreamState.STREAMING)
        if (!isPictureShown) {
            val isReopened = reportNotStarted(
                reason = if (outcome == null) CameraPreviewStartFailureReason.NO_PICTURE else CameraPreviewStartFailureReason.CAMERA_ERROR,
                canConfigurationHelp = previewView.isShown && !isCameraUnavailable(),
                cause = (outcome as? Outcome.Error)?.error?.cause,
            )
            if (isReopened) return
            countingBlackDuration { pictures(previewView, isStaleStreamPossible).first() }
        }
        reportStarted()
    }

    private suspend fun <T> countingBlackDuration(block: suspend () -> T): T {
        val wait = Wait()
        openWait = wait
        try {
            return block().also { close(wait) }
        } finally {
            endUnansweredWait(
                wait = wait,
                isLeaving = !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
            )
        }
    }

    /** Returns how long the wait took, or null when it was closed before. */
    private fun close(wait: Wait): Duration? {
        if (openWait !== wait) return null
        openWait = null
        return wait.startedAt.elapsedNow().also { waited -> visitBlackDuration += waited }
    }

    private fun endUnansweredWait(wait: Wait, isLeaving: Boolean) {
        val waited = close(wait) ?: return
        // Black time that another app or the phone causes says nothing about the configuration.
        if (!isCameraUnavailable()) progress.addBlackDuration(waited)
        if (!isLeaving || waited < SHORTEST_REPORTED_VISIT) return
        val failedConfiguration = progress.configuration
        val nextConfiguration = if (progress.isBlackDurationLimitReached && !isCameraUnavailable()) {
            progress.moveToNextConfiguration(hadVendorExtension = session.canVendorExtensionBeTheCause)
        } else {
            null
        }
        sendNotStarted(
            reason = CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE,
            nextConfiguration = nextConfiguration,
            cause = null,
            configuration = failedConfiguration,
        )
    }

    private fun reportStarted() {
        progress.onPictureShown()
        if (!isStartReported) {
            isStartReported = true
            onResult(
                CameraPreviewStartResult.Started(
                    configuration = progress.configuration,
                    blackDuration = visitBlackDuration,
                    sessionDetails = session.details(),
                ),
            )
        }
        visitBlackDuration = Duration.ZERO
    }

    /** Returns true when the camera is opened again with the next configuration. */
    private fun reportNotStarted(
        reason: CameraPreviewStartFailureReason,
        canConfigurationHelp: Boolean,
        cause: Throwable?,
    ): Boolean {
        val failedConfiguration = progress.configuration
        val nextConfiguration = if (canConfigurationHelp) {
            progress.moveToNextConfiguration(hadVendorExtension = session.canVendorExtensionBeTheCause)
        } else {
            null
        }
        sendNotStarted(reason, nextConfiguration, cause, failedConfiguration)
        if (nextConfiguration == null) return false
        session.reopen()
        return true
    }

    private fun sendNotStarted(
        reason: CameraPreviewStartFailureReason,
        nextConfiguration: CameraSessionConfiguration?,
        cause: Throwable?,
        configuration: CameraSessionConfiguration,
    ) {
        isStartReported = false
        Log.w("CameraK", "Viewfinder is black: reason=$reason configuration=$configuration next=$nextConfiguration", cause)
        onResult(
            CameraPreviewStartResult.NotStarted(
                configuration = configuration,
                blackDuration = visitBlackDuration,
                sessionDetails = session.details(),
                reason = reason,
                nextConfiguration = nextConfiguration,
                cause = cause,
            ),
        )
    }

    private fun pictures(previewView: PreviewView, isStaleStreamPossible: Boolean) = previewView.previewStreamState.asFlow()
        .dropWhile { state -> isStaleStreamPossible && state == PreviewView.StreamState.STREAMING }
        .dropWhile { state -> state != PreviewView.StreamState.STREAMING }
        .map { Outcome.Picture }

    /** Errors that CameraX does not recover from by itself and that another configuration can avoid. */
    private fun sessionErrors() = flow {
        while (session.cameraInfo == null) delay(CAMERA_BOUND_CHECK_INTERVAL)
        session.cameraInfo?.cameraState?.asFlow()?.collect { state -> state.error?.let { error -> emit(error) } }
    }
        .dropWhile { error -> error.code !in SESSION_ERROR_CODES }
        .map { error -> Outcome.Error(error) }

    /** Another app uses the camera or the phone blocks it, so another configuration would stay black too. */
    private fun isCameraUnavailable(): Boolean =
        session.cameraInfo?.cameraState?.value?.error?.let { error -> error.code in UNAVAILABLE_ERROR_CODES } == true

    private class Wait {
        val startedAt = TimeSource.Monotonic.markNow()
    }

    private sealed interface Outcome {
        data object Picture : Outcome

        data class Error(val error: CameraState.StateError) : Outcome
    }

    private companion object {
        val SESSION_ERROR_CODES = setOf(
            CameraState.ERROR_STREAM_CONFIG,
            CameraState.ERROR_CAMERA_FATAL_ERROR,
        )
        val UNAVAILABLE_ERROR_CODES = setOf(
            CameraState.ERROR_CAMERA_IN_USE,
            CameraState.ERROR_MAX_CAMERAS_IN_USE,
            CameraState.ERROR_CAMERA_DISABLED,
            CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED,
        )
        val CAMERA_BOUND_CHECK_INTERVAL = 50.milliseconds

        /** A working camera can need this long, so an earlier exit says nothing about it. */
        val SHORTEST_REPORTED_VISIT = 1.seconds
    }
}
