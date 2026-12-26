package core.domain.camera.controller

import android.util.Log
import androidx.camera.core.CameraState
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import core.domain.camera.enums.CameraSessionConfiguration
import core.domain.camera.result.CameraPreviewStartFailureReason
import core.domain.camera.result.CameraPreviewStartResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    interface Session {
        val cameraState: CameraState?
        val canVendorExtensionBeTheCause: Boolean
        fun details(): Map<String, String>
        fun reopen()
    }

    private var watchJob: Job? = null
    private var isStopped = false
    private var isStartReported = false

    /** Null when no picture is awaited. A camera that opens again for the same visit keeps it. */
    private var visit: BlackVisit? = null

    /** The state of a camera outlives its session, so the error of the session before is still there after a reopen. */
    private var reportedError: CameraState.StateError? = null

    fun watch(previewView: PreviewView) {
        isStopped = false
        watchJob?.cancel()
        val watchedConfiguration = progress.configuration
        watchJob = lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (progress.configuration != watchedConfiguration) {
                    session.reopen()
                    return@repeatOnLifecycle
                }
                try {
                    awaitPicture(previewView)
                } finally {
                    if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) leave()
                }
            }
        }
    }

    /** Reports a viewfinder that was still black before it returns, so the caller may remove its listener after it. */
    fun stop() {
        isStopped = true
        leave()
        watchJob?.cancel()
        watchJob = null
    }

    /** Another configuration cannot open a camera that the phone does not have or does not offer now. */
    fun onBindFailed(cause: Exception, isCameraAvailable: Boolean) {
        val isScreenGone = isStopped || lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED
        if (isScreenGone) return
        watchJob?.cancel()
        reportNotStarted(CameraPreviewStartFailureReason.BIND_FAILED, canConfigurationHelp = isCameraAvailable, cause = cause)
    }

    private suspend fun awaitPicture(previewView: PreviewView) {
        val visit = visit ?: BlackVisit().also { newVisit -> visit = newVisit }
        val openedAt = timeSource.markNow()
        var checkedAt = openedAt
        // The stream state of the session before can still say STREAMING for a moment.
        var isStalePicturePossible = previewView.isStreaming
        while (true) {
            if (!previewView.isStreaming) isStalePicturePossible = false
            val isPictureShown = previewView.isStreaming &&
                (!isStalePicturePossible || openedAt.elapsedNow() >= STALE_PICTURE_LIMIT)
            if (isPictureShown) {
                reportStarted(visit)
                return
            }
            delay(CHECK_INTERVAL)
            val elapsed = checkedAt.elapsedNow()
            checkedAt = timeSource.markNow()
            if (previewView.isStreaming || !previewView.isShown) continue
            visit.addBlackDuration(elapsed, isCausedByTheSession = !isCameraUnavailable())
            if (reopenIfBlack(visit)) return
        }
    }

    /** Returns true when the camera is opened again with the next configuration. */
    private fun reopenIfBlack(visit: BlackVisit): Boolean {
        val sessionError = session.cameraState?.error
            ?.takeIf { error -> error.code in SESSION_ERROR_CODES && error !== reportedError }
        if (sessionError != null) {
            reportedError = sessionError
            return reportNotStarted(CameraPreviewStartFailureReason.CAMERA_ERROR, canConfigurationHelp = true, cause = sessionError.cause)
        }
        val isSessionBlack = visit.sessionBlackDuration >= progress.remainingBlackDuration
        val isOpenedAgainForIt = isSessionBlack && progress.configuration != CameraSessionConfiguration.entries.last()
        val isUserWaitingLong = visit.blackDuration >= progress.blackDurationLimit && !visit.isReported
        if (!isOpenedAgainForIt && !isUserWaitingLong) return false
        return reportNotStarted(CameraPreviewStartFailureReason.NO_PICTURE, canConfigurationHelp = isSessionBlack, cause = null)
    }

    private fun leave() {
        val visit = visit ?: return
        this.visit = null
        if (visit.blackDuration < SHORTEST_COUNTED_VISIT) return
        progress.addBlackDuration(visit.sessionBlackDuration)
        report(
            visit = visit,
            reason = CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE,
            canConfigurationHelp = progress.isBlackDurationLimitReached,
            cause = null,
        )
    }

    private fun reportStarted(visit: BlackVisit) {
        this.visit = null
        progress.onPictureShown()
        if (isStartReported) return
        isStartReported = true
        onResult(
            CameraPreviewStartResult.Started(
                configuration = progress.configuration,
                blackDuration = visit.blackDuration,
                sessionDetails = session.details(),
            ),
        )
    }

    private fun reportNotStarted(
        reason: CameraPreviewStartFailureReason,
        canConfigurationHelp: Boolean,
        cause: Throwable?,
    ): Boolean {
        val visit = visit ?: BlackVisit().also { newVisit -> visit = newVisit }
        val nextConfiguration = report(visit, reason, canConfigurationHelp, cause) ?: return false
        Log.i("CameraK", "Opening the camera again with $nextConfiguration")
        session.reopen()
        return true
    }

    private fun report(
        visit: BlackVisit,
        reason: CameraPreviewStartFailureReason,
        canConfigurationHelp: Boolean,
        cause: Throwable?,
    ): CameraSessionConfiguration? {
        val failedConfiguration = progress.configuration
        val nextConfiguration = if (canConfigurationHelp) {
            progress.moveToNextConfiguration(hadVendorExtension = session.canVendorExtensionBeTheCause)
        } else {
            null
        }
        isStartReported = false
        visit.onReported(isConfigurationChanged = nextConfiguration != null)
        Log.w("CameraK", "Viewfinder is black: reason=$reason configuration=$failedConfiguration next=$nextConfiguration", cause)
        onResult(
            CameraPreviewStartResult.NotStarted(
                configuration = failedConfiguration,
                blackDuration = visit.blackDuration,
                sessionDetails = session.details(),
                reason = reason,
                nextConfiguration = nextConfiguration,
                cause = cause,
            ),
        )
        return nextConfiguration
    }

    /** Another app uses the camera or the phone blocks it, so another configuration would stay black too. */
    private fun isCameraUnavailable(): Boolean {
        val cameraState = session.cameraState ?: return false
        return cameraState.type == CameraState.Type.PENDING_OPEN || cameraState.error?.code in UNAVAILABLE_ERROR_CODES
    }

    private val PreviewView.isStreaming: Boolean
        get() = previewStreamState.value == PreviewView.StreamState.STREAMING

    private class BlackVisit {
        var blackDuration = Duration.ZERO
            private set

        /** The part of [blackDuration] that the current configuration can be the cause of. */
        var sessionBlackDuration = Duration.ZERO
            private set

        var isReported = false
            private set

        fun addBlackDuration(duration: Duration, isCausedByTheSession: Boolean) {
            blackDuration += duration
            if (isCausedByTheSession) sessionBlackDuration += duration
        }

        fun onReported(isConfigurationChanged: Boolean) {
            // The next configuration gets its own report when it stays black too.
            isReported = !isConfigurationChanged
            if (isConfigurationChanged) sessionBlackDuration = Duration.ZERO
        }
    }

    private companion object {
        /** Errors that CameraX does not recover from by itself and that another configuration can avoid. */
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
        val CHECK_INTERVAL = 100.milliseconds
        val STALE_PICTURE_LIMIT = 1.seconds

        /** A working camera can need this long, so an earlier exit says nothing about it. */
        val SHORTEST_COUNTED_VISIT = 1.seconds
    }
}
