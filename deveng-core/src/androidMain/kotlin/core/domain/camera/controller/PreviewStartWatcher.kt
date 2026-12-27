package core.domain.camera.controller

import android.annotation.SuppressLint
import android.hardware.camera2.CameraAccessException
import android.util.Log
import android.view.SurfaceView
import android.view.TextureView
import androidx.camera.camera2.internal.compat.CameraAccessExceptionCompat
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
import java.util.concurrent.TimeoutException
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
        /** Null until the camera is bound. */
        val cameraState: CameraState?
        val canVendorExtensionBeTheCause: Boolean

        /** The lens and the photo or video mode. A picture in one of them does not show that the others work. */
        val view: String

        fun isStreaming(previewView: PreviewView): Boolean =
            previewView.previewStreamState.value == PreviewView.StreamState.STREAMING

        /** Without a surface from the view no configuration can show a picture. */
        fun hasSurface(previewView: PreviewView): Boolean = previewView.hasSurface()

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

    /** Returns false when the app closed the camera because of a report about the view before. */
    fun watch(previewView: PreviewView): Boolean {
        isStopped = false
        val isViewChanged = visit.let { visit -> visit != null && visit.view != session.view }
        if (isViewChanged) leave()
        if (isStopped) return false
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
        return true
    }

    /** Reports a viewfinder that was still black before it returns, so the caller may remove its listener after it. */
    fun stop() {
        isStopped = true
        leave()
        watchJob?.cancel()
        watchJob = null
    }

    /**
     * Another configuration helps only when CameraX says that the phone does not support this one, which it does with an
     * [IllegalArgumentException]. It cannot open a camera that the phone does not have or does not offer now.
     */
    fun onBindFailed(cause: Exception, isCameraAvailable: Boolean) {
        val isScreenGone = isStopped || lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED
        if (isScreenGone) return
        watchJob?.cancel()
        reportNotStarted(
            reason = CameraPreviewStartFailureReason.BIND_FAILED,
            canConfigurationHelp = isCameraAvailable && cause is IllegalArgumentException,
            cause = cause,
        )
    }

    private suspend fun awaitPicture(previewView: PreviewView) {
        val visit = openVisit()
        val openedAt = timeSource.markNow()
        var checkedAt = openedAt
        // The stream state of the session before can still say STREAMING for a moment.
        var isStalePicturePossible = session.isStreaming(previewView)
        while (true) {
            if (!session.isStreaming(previewView)) isStalePicturePossible = false
            val isPictureShown = session.isStreaming(previewView) &&
                (!isStalePicturePossible || openedAt.elapsedNow() >= STALE_PICTURE_LIMIT)
            if (isPictureShown) {
                reportStarted(visit)
                return
            }
            delay(CHECK_INTERVAL)
            // No picture can arrive while the main thread is blocked, so a long gap is not all black time.
            val elapsed = checkedAt.elapsedNow().coerceAtMost(LONGEST_CHECK_GAP)
            checkedAt = timeSource.markNow()
            if (session.isStreaming(previewView) || !previewView.isShown) continue
            visit.hadSurface = session.hasSurface(previewView)
            visit.addBlackDuration(elapsed, isCausedByTheSession = canSessionBeTheCause(visit))
            // After an error the camera starts from nothing again, so the time before it says nothing.
            if (session.cameraState?.type != CameraState.Type.OPEN) visit.forgetSessionBlackDuration()
            if (session.cameraState?.error != null) progress.onCameraError()
            if (visit.isRetryDue(elapsed)) {
                session.reopen()
                return
            }
            if (reopenIfBlack(visit)) return
        }
    }

    private fun reopenIfBlack(visit: BlackVisit): Boolean {
        val sessionError = session.cameraState?.error
            ?.takeIf { error -> error.code == CameraState.ERROR_STREAM_CONFIG && error !== reportedError }
        if (sessionError != null) {
            reportedError = sessionError
            return retryRefusedSession(visit, sessionError.cause)
        }
        val isSessionBlack = visit.sessionBlackDuration >= progress.remainingBlackDuration
        // While the session can still be the cause, its own limit comes soon and names the next configuration.
        val isWaitReported = !visit.isReported && visit.configurationBlackDuration >= progress.blackDurationLimit &&
            !(progress.isOtherConfigurationLeft && canSessionBeTheCause(visit))
        if (!(isSessionBlack && progress.isOtherConfigurationLeft) && !isWaitReported) return false
        if (isSessionBlack && progress.isOtherConfigurationLeft && progress.openAgainWithTheSameConfiguration()) {
            Log.i("CameraK", "Viewfinder is black: opening the camera again with ${progress.configuration}")
            visit.restartDurations()
            session.reopen()
            return true
        }
        return reportNotStarted(CameraPreviewStartFailureReason.NO_PICTURE, canConfigurationHelp = isSessionBlack, cause = null)
    }

    /** CameraX does not try a session again by itself after this error. */
    @SuppressLint("RestrictedApi") // CameraX has no public type for the reason of a refused session.
    private fun retryRefusedSession(visit: BlackVisit, cause: Throwable?): Boolean {
        when {
            // The view gave no surface in time, for example because it was hidden.
            cause is TimeoutException -> {
                session.reopen()
                return true
            }
            // The camera is busy, disconnected or its service has a problem. It is reported, but never changes the configuration.
            cause is CameraAccessExceptionCompat || cause?.cause is CameraAccessException -> visit.retryAfter(RETRY_WAITS.first())
            else -> {
                val wait = RETRY_WAITS.getOrNull(visit.refusedSessionCount++)
                    ?: return reportNotStarted(CameraPreviewStartFailureReason.CAMERA_ERROR, canConfigurationHelp = true, cause = cause)
                visit.retryAfter(wait)
            }
        }
        return false
    }

    private fun leave() {
        val visit = visit ?: return
        this.visit = null
        progress.onLeft()
        if (visit.blackDuration < SHORTEST_COUNTED_VISIT) return
        progress.addBlackDuration(visit.sessionBlackDuration)
        if (visit.isReported) return
        report(
            visit = visit,
            reason = CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE,
            // A user who leaves early says nothing about the camera. The next visit still has to stay black for a while.
            canConfigurationHelp = false,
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
        val visit = openVisit()
        val nextConfiguration = report(visit, reason, canConfigurationHelp, cause) ?: return false
        // The app may have closed the camera when it got the report.
        if (isStopped) return true
        visit.startNextConfiguration()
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
        visit.isReported = true
        Log.w("CameraK", "Viewfinder is black: reason=$reason configuration=$failedConfiguration next=$nextConfiguration", cause)
        onResult(
            CameraPreviewStartResult.NotStarted(
                configuration = failedConfiguration,
                blackDuration = visit.blackDuration,
                sessionDetails = session.details() + ("hadPreviewSurface" to visit.hadSurface.toString()),
                reason = reason,
                nextConfiguration = nextConfiguration,
                cause = cause,
            ),
        )
        return nextConfiguration
    }

    private fun openVisit(): BlackVisit = visit ?: BlackVisit(view = session.view).also { newVisit -> visit = newVisit }

    /**
     * True only while the camera is open and the view has a surface for the picture. No configuration can avoid the
     * other causes, for example a slow start, a missing permission, another app that uses the camera, or a camera
     * service that restarts.
     */
    private fun canSessionBeTheCause(visit: BlackVisit): Boolean =
        session.cameraState?.type == CameraState.Type.OPEN && visit.hadSurface && !visit.isRetryPending

    private class BlackVisit(val view: String) {
        var blackDuration = Duration.ZERO
            private set

        /** The part of [blackDuration] with the current configuration, also while the camera is still opening. */
        var configurationBlackDuration = Duration.ZERO
            private set

        /** The part of [configurationBlackDuration] that the configuration can be the cause of. */
        var sessionBlackDuration = Duration.ZERO
            private set

        var refusedSessionCount = 0

        /** From the last check, because a view that leaves the screen has no surface any more when the visit is reported. */
        var hadSurface = false

        /** One report is enough while nothing about the session changes. */
        var isReported = false

        private var retryWait: Duration? = null

        val isRetryPending: Boolean
            get() = retryWait != null

        fun addBlackDuration(duration: Duration, isCausedByTheSession: Boolean) {
            blackDuration += duration
            configurationBlackDuration += duration
            if (isCausedByTheSession) sessionBlackDuration += duration
        }

        fun retryAfter(wait: Duration) {
            retryWait = wait
        }

        fun isRetryDue(elapsed: Duration): Boolean {
            val remainingWait = (retryWait ?: return false) - elapsed
            retryWait = remainingWait.takeIf { wait -> wait.isPositive() }
            return retryWait == null
        }

        fun forgetSessionBlackDuration() {
            sessionBlackDuration = Duration.ZERO
        }

        fun restartDurations() {
            configurationBlackDuration = Duration.ZERO
            sessionBlackDuration = Duration.ZERO
        }

        fun startNextConfiguration() {
            restartDurations()
            isReported = false
            refusedSessionCount = 0
        }
    }

    private companion object {
        /** The waits before a refused session is tried again. The refusal after the last one changes the configuration. */
        val RETRY_WAITS = listOf(1.seconds, 3.seconds)
        val CHECK_INTERVAL = 100.milliseconds
        val LONGEST_CHECK_GAP = 500.milliseconds
        val STALE_PICTURE_LIMIT = 1.seconds

        /** A working camera can need this long, so an earlier exit says nothing about it. */
        val SHORTEST_COUNTED_VISIT = 1.seconds
    }
}

/** CameraX puts the view that gives the surface directly into the [PreviewView]. */
internal fun PreviewView.hasSurface(): Boolean = (0 until childCount).any { index ->
    when (val child = getChildAt(index)) {
        is TextureView -> child.isAvailable
        is SurfaceView -> child.holder.surface.isValid
        else -> false
    }
}
