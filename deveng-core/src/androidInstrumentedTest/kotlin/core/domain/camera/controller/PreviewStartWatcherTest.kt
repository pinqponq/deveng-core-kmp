package core.domain.camera.controller

import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.camera2.internal.compat.CameraAccessExceptionCompat
import androidx.camera.core.CameraState
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import core.domain.camera.enums.CameraSessionConfiguration
import core.domain.camera.result.CameraPreviewStartFailureReason
import core.domain.camera.result.CameraPreviewStartResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeoutException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** The preview view has no camera here, so it stays black like on a phone that cannot start the session. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PreviewStartWatcherTest {

    private val results = Channel<CameraPreviewStartResult>(Channel.UNLIMITED)
    private val timeSource = TestTimeSource()
    private val progress = PreviewStartProgress(blackDurationLimit = 5.seconds)
    private val session = FakeSession()

    @Test
    fun watch_withABlackViewfinder_opensTheCameraWithEveryConfigurationAndThenStops() = withWatcher { scenario ->
        session.canVendorExtensionBeTheCause = true

        val changes = List(2) {
            scenario.passBlackTime(5.seconds)
            assertTrue(results.isEmpty)
            scenario.passBlackTime(3.seconds)
            awaitNotStarted()
        }
        scenario.passBlackTime(5.seconds)
        val notStarted = changes + awaitNotStarted()

        assertEquals(List(3) { CameraPreviewStartFailureReason.NO_PICTURE }, notStarted.map { result -> result.reason })
        assertEquals(
            listOf(
                CameraSessionConfiguration.FULL to CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION,
                CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION to CameraSessionConfiguration.BASIC,
                CameraSessionConfiguration.BASIC to null,
            ),
            notStarted.map { result -> result.configuration to result.nextConfiguration },
        )
        assertEquals(4, session.reopenCount)
        assertEquals(21.seconds, notStarted.last().blackDuration)
    }

    @Test
    fun watch_whenTheUserLeavesABlackViewfinder_reportsItWithoutAnotherConfiguration() = withWatcher { scenario ->
        scenario.passBlackTime(2.seconds)

        scenario.moveToState(Lifecycle.State.CREATED)

        val result = awaitNotStarted()
        assertEquals(CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE, result.reason)
        assertNull(result.nextConfiguration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun watch_afterManyShortBlackVisits_changesTheConfigurationOnlyAfterTwoLongerOpenings() = withWatcher { scenario ->
        repeat(4) {
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.passBlackTime(2.seconds)
            scenario.moveToState(Lifecycle.State.CREATED)
        }
        val visits = List(4) { awaitNotStarted() }
        assertEquals(List(4) { CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE }, visits.map { result -> result.reason })
        assertEquals(List(4) { null }, visits.map { result -> result.nextConfiguration })
        assertEquals(0, session.reopenCount)

        scenario.moveToState(Lifecycle.State.RESUMED)
        scenario.passBlackTime(3.seconds)
        assertEquals(1, session.reopenCount)
        scenario.passBlackTime(2_900.milliseconds)
        assertTrue(results.isEmpty)
        scenario.passBlackTime(100.milliseconds)

        assertEquals(CameraSessionConfiguration.BASIC, awaitNotStarted().nextConfiguration)
        assertEquals(2, session.reopenCount)
    }

    @Test
    fun watch_withManyVeryShortVisits_keepsTheConfiguration() = withWatcher { scenario ->
        repeat(8) {
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.passBlackTime(900.milliseconds)
            scenario.moveToState(Lifecycle.State.CREATED)
        }

        assertTrue(results.isEmpty)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(progress.blackDurationLimit, progress.remainingBlackDuration)
    }

    @Test
    fun watch_whileAnotherAppUsesTheCamera_reportsItAndKeepsTheConfiguration() = withWatcher { scenario ->
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.PENDING_OPEN) }

        scenario.passBlackTime(6.seconds)

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)

        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN) }
        scenario.passBlackTimeUntilTheConfigurationChanges()

        assertEquals(CameraSessionConfiguration.BASIC, awaitNotStarted().nextConfiguration)
    }

    @Test
    fun watch_whenThePhoneRefusesTheSessionThreeTimes_waitsBetweenTheTriesAndOpensTheNextConfiguration() =
        withWatcher { scenario ->
            val cause = IllegalStateException("Session configuration failed")

            scenario.refuseSession(cause)
            assertEquals(0, session.reopenCount)
            scenario.passBlackTime(1.seconds)
            assertEquals(1, session.reopenCount)
            scenario.refuseSession(cause)
            scenario.passBlackTime(2.seconds)
            assertEquals(1, session.reopenCount)
            scenario.passBlackTime(1.seconds)
            assertEquals(2, session.reopenCount)
            assertTrue(results.isEmpty)
            scenario.refuseSession(cause)

            val result = awaitNotStarted()
            assertEquals(CameraPreviewStartFailureReason.CAMERA_ERROR, result.reason)
            assertSame(cause, result.cause)
            assertEquals(CameraSessionConfiguration.BASIC, result.nextConfiguration)
            assertTrue(results.isEmpty)
        }

    @Test
    fun watch_whenThePhoneRefusesTheLastConfiguration_reportsItAndStopsTrying() = withWatcher { scenario ->
        progress.startFrom(CameraSessionConfiguration.BASIC)
        scenario.onActivity { session.watcher.watch(session.previewView) }

        scenario.refuseSessionThreeTimes(IllegalStateException("Session configuration failed"))
        scenario.passBlackTime(10.seconds)

        val result = awaitNotStarted()
        assertEquals(CameraPreviewStartFailureReason.CAMERA_ERROR, result.reason)
        assertNull(result.nextConfiguration)
        assertEquals(2, session.reopenCount)
        assertTrue(results.isEmpty)
    }

    @Test
    fun watch_whenAPhoneThatWorkedBeforeRefusesTheSession_keepsTheConfiguration() = withWatcher { scenario ->
        progress.onPictureShown()

        scenario.refuseSessionThreeTimes(IllegalStateException("Session configuration failed"))

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(2, session.reopenCount)
    }

    @Test
    fun watch_whileTheCameraIsNotAccessible_triesAgainWithTheSameConfiguration() = withWatcher { scenario ->
        val reasons = listOf(
            CameraAccessExceptionCompat.CAMERA_IN_USE,
            CameraAccessExceptionCompat.MAX_CAMERAS_IN_USE,
            CameraAccessExceptionCompat.CAMERA_DISABLED,
            CameraAccessExceptionCompat.CAMERA_DISCONNECTED,
            CameraAccessExceptionCompat.CAMERA_ERROR,
        )
        // Android wraps the reason when the camera is taken while the session is configured.
        val busyWhileConfiguring = IllegalStateException("Busy", CameraAccessException(CameraAccessException.CAMERA_IN_USE))
        val causes = reasons.map(::CameraAccessExceptionCompat) + List(3) { busyWhileConfiguring }
        for (cause in causes) {
            scenario.refuseSession(cause)
            scenario.passBlackTime(1.seconds)
        }
        session.isStreaming = true

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(causes.size, session.reopenCount)
    }

    @Test
    fun watch_whenTheServiceRestartsDuringTheSecondOpening_startsTheTimeFromZero() = withWatcher { scenario ->
        scenario.passBlackTime(5.seconds)
        assertEquals(1, session.reopenCount)
        val error = CameraState.StateError.create(CameraState.ERROR_CAMERA_FATAL_ERROR)
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.CLOSED, error) }
        scenario.passBlackTime(100.milliseconds)
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN) }

        scenario.passBlackTime(4.seconds)
        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun watch_whenTheUserLeavesDuringTheSecondOpening_triesTheSameConfigurationAgainInTheNextVisit() =
        withWatcher { scenario ->
            scenario.passBlackTime(5.seconds)
            scenario.passBlackTime(1.seconds)
            scenario.moveToState(Lifecycle.State.CREATED)
            assertNull(awaitNotStarted().nextConfiguration)

            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.passBlackTime(3.seconds)
            assertEquals(2, session.reopenCount)
            session.isStreaming = true

            assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        }

    @Test
    fun watch_whenARefusedSessionWorksOnTheNextTry_keepsTheConfiguration() = withWatcher { scenario ->
        scenario.refuseSession(IllegalStateException("The camera service had a problem"))
        scenario.passBlackTime(1.seconds)

        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun watch_whenTheCameraRecoversFromAnError_forgetsTheBlackTimeBeforeIt() = withWatcher { scenario ->
        scenario.passBlackTime(4_500.milliseconds)
        val error = CameraState.StateError.create(CameraState.ERROR_OTHER_RECOVERABLE_ERROR)
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPENING, error) }
        scenario.passBlackTime(100.milliseconds)
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN) }

        scenario.passBlackTime(4.seconds)
        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun watch_whenTheCameraServiceHangsOnce_opensTheSameConfigurationAgain() = withWatcher { scenario ->
        scenario.passBlackTime(5.seconds)
        assertEquals(1, session.reopenCount)
        scenario.passBlackTime(2_900.milliseconds)

        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun watch_whileTheCameraIsStillOpening_reportsItAndKeepsTheConfiguration() = withWatcher { scenario ->
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPENING) }

        scenario.passBlackTime(5.seconds)

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    @Test
    fun watch_whenTheOpenedCameraStaysBlack_sendsOneReportWithTheNextConfiguration() = withWatcher { scenario ->
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPENING) }
        scenario.passBlackTime(500.milliseconds)
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN) }

        scenario.passBlackTimeUntilTheConfigurationChanges()

        assertEquals(CameraSessionConfiguration.BASIC, awaitNotStarted().nextConfiguration)
        assertTrue(results.isEmpty)
    }

    @Test
    fun watch_whenTheAppClosesTheCameraOnALensSwitch_doesNotWatchTheNewLens() = withWatcher { scenario ->
        session.onReport = { session.watcher.stop() }
        scenario.passBlackTime(2.seconds)
        var isWatching = true

        scenario.onActivity {
            session.view = "FRONT"
            isWatching = session.watcher.watch(session.previewView)
        }

        assertFalse(isWatching)
    }

    @Test
    fun watch_whenTheUserSwitchesABlackLens_reportsItAndKeepsItsBlackTime() = withWatcher { scenario ->
        scenario.passBlackTime(2.seconds)

        scenario.onActivity {
            session.view = "FRONT"
            session.watcher.watch(session.previewView)
        }

        assertEquals(CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE, awaitNotStarted().reason)
        assertEquals(3.seconds, progress.remainingBlackDuration)
    }

    @Test
    fun watch_whenTheAppClosesTheCameraOnTheReport_doesNotOpenItAgain() = withWatcher { scenario ->
        session.onReport = { session.watcher.stop() }

        scenario.passBlackTimeUntilTheConfigurationChanges()

        assertEquals(CameraPreviewStartFailureReason.NO_PICTURE, awaitNotStarted().reason)
        assertTrue(results.isEmpty)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun watch_whenTheUserLeavesAfterTheReport_reportsNothingMore() = withWatcher { scenario ->
        progress.startFrom(CameraSessionConfiguration.BASIC)
        scenario.onActivity { session.watcher.watch(session.previewView) }
        scenario.passBlackTime(5.seconds)
        awaitNotStarted()

        scenario.moveToState(Lifecycle.State.CREATED)

        assertTrue(results.isEmpty)
    }

    @Test
    fun watch_withAHiddenViewfinder_countsNoBlackTime() = withWatcher { scenario ->
        scenario.onActivity {
            session.previewView.visibility = View.GONE
            timeSource += TIME_STEP
        }
        awaitStreamCheck()
        scenario.onActivity { session.previewView.visibility = View.VISIBLE }

        scenario.passBlackTime(500.milliseconds)
        scenario.moveToState(Lifecycle.State.CREATED)

        assertTrue(results.isEmpty)
        assertEquals(progress.blackDurationLimit, progress.remainingBlackDuration)
    }

    @Test
    fun watch_whenTheCameraWorkedBefore_reportsABlackViewfinderAndKeepsTheConfiguration() = withWatcher { scenario ->
        progress.onPictureShown()

        scenario.passBlackTime(6.seconds)

        val result = awaitNotStarted()
        assertEquals(CameraPreviewStartFailureReason.NO_PICTURE, result.reason)
        assertNull(result.nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(0, session.reopenCount)
        assertTrue(results.isEmpty)
    }

    @Test
    fun onBindFailed_whenTheCameraWorkedBefore_keepsTheConfiguration() = withWatcher { scenario ->
        progress.onPictureShown()

        scenario.onActivity {
            session.watcher.onBindFailed(IllegalArgumentException("bind failed"), isCameraAvailable = true)
        }

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun watch_whileTheCameraIsNotBoundYet_reportsItAndKeepsTheConfiguration() = withWatcher { scenario ->
        session.cameraState = null

        scenario.passBlackTime(6.seconds)
        session.isStreaming = true

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun watch_whenTheNextConfigurationShowsAPicture_reportsItsStart() = withWatcher { scenario ->
        scenario.passBlackTimeUntilTheConfigurationChanges()
        assertEquals(CameraSessionConfiguration.BASIC, awaitNotStarted().nextConfiguration)

        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.BASIC, awaitStarted().configuration)
    }

    @Test
    fun watch_whenAPictureReturnsAfterABlackViewfinder_reportsASecondStart() = withWatcher { scenario ->
        session.isStreaming = true
        awaitStarted()
        session.isStreaming = false
        scenario.onActivity { session.watcher.watch(session.previewView) }
        scenario.passBlackTime(6.seconds)
        assertNull(awaitNotStarted().nextConfiguration)

        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
    }

    @Test
    fun watch_whileTheViewStillShowsTheSessionBefore_waitsBeforeItReportsAStart() = withWatcher { scenario ->
        scenario.onActivity {
            session.isStreaming = true
            session.watcher.watch(session.previewView)
        }
        awaitStreamCheck()
        assertTrue(results.isEmpty)

        scenario.onActivity { timeSource += 1.seconds }

        awaitStarted()
    }

    @Test
    fun watch_whileTheCameraServiceIsDown_reportsItAndKeepsTheConfiguration() = withWatcher { scenario ->
        val fatalError = CameraState.StateError.create(CameraState.ERROR_CAMERA_FATAL_ERROR)
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.CLOSED, fatalError) }

        scenario.passBlackTime(6.seconds)

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    @Test
    fun watch_whenTheOpenedCameraServiceRestarts_reportsItAndKeepsTheConfiguration() =
        assertKeepsTheConfigurationAfter(CameraState.Type.CLOSED, CameraState.ERROR_CAMERA_FATAL_ERROR)

    @Test
    fun watch_whenTheOpenedCameraHasARecoverableError_reportsItAndKeepsTheConfiguration() =
        assertKeepsTheConfigurationAfter(CameraState.Type.OPENING, CameraState.ERROR_OTHER_RECOVERABLE_ERROR)

    @Test
    fun watch_whenAnotherAppTakesTheOpenedCamera_reportsItAndKeepsTheConfiguration() =
        assertKeepsTheConfigurationAfter(CameraState.Type.PENDING_OPEN, CameraState.ERROR_CAMERA_IN_USE)

    @Test
    fun watch_whileThePermissionDialogIsOpen_countsNoTimeAgainstTheConfiguration() = withWatcher { scenario ->
        // Without the permission the camera cannot open, and CameraX keeps trying.
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPENING) }
        scenario.passBlackTime(20.seconds)
        assertNull(awaitNotStarted().nextConfiguration)

        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN) }
        scenario.passBlackTime(1.seconds)
        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun watch_whenTheMainThreadWasBlocked_countsOnlyAShortPartOfTheGap() = withWatcher { scenario ->
        scenario.onActivity { timeSource += 10.seconds }
        awaitStreamCheck()

        scenario.passBlackTime(1.seconds)
        scenario.moveToState(Lifecycle.State.CREATED)

        assertEquals(1_500.milliseconds, awaitNotStarted().blackDuration)
    }

    @Test
    fun watch_whenTheViewGaveNoSurfaceInTime_opensTheCameraAgainWithTheSameConfiguration() = withWatcher { scenario ->
        val surfaceError = CameraState.StateError.create(CameraState.ERROR_STREAM_CONFIG, TimeoutException())
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN, surfaceError) }

        scenario.passBlackTime(500.milliseconds)
        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun watch_whenTheSurfaceComesOnlyAfterTheTimeout_keepsTheConfiguration() = withWatcher { scenario ->
        // Earlier black visits leave only the shortest limit.
        progress.addBlackDuration(4.seconds)
        session.hasSurface = false
        scenario.passBlackTime(4_900.milliseconds)
        val surfaceError = CameraState.StateError.create(CameraState.ERROR_STREAM_CONFIG, TimeoutException())
        scenario.onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN, surfaceError) }
        scenario.passBlackTime(50.milliseconds)
        session.hasSurface = true

        scenario.passBlackTime(1_500.milliseconds)
        session.isStreaming = true

        assertEquals(CameraSessionConfiguration.FULL, awaitStarted().configuration)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun watch_whileTheViewHasNoSurface_reportsItAndKeepsTheConfiguration() = withWatcher { scenario ->
        session.hasSurface = false

        scenario.passBlackTime(6.seconds)

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun stop_afterTheViewLostItsSurface_reportsTheSurfaceOfTheLastCheck() = withWatcher { scenario ->
        scenario.passBlackTime(2.seconds)

        scenario.onActivity {
            session.hasSurface = false
            session.watcher.stop()
        }

        assertEquals("true", awaitNotStarted().sessionDetails["hadPreviewSurface"])
    }

    @Test
    fun hasSurface_withATextureView_isTrueOnceItsSurfaceIsAvailable() = withWatcher { scenario ->
        val isAvailable = CompletableDeferred<Unit>()
        scenario.onActivity { activity ->
            val textureView = TextureView(activity)
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                    isAvailable.complete(Unit)
                }

                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
            session.previewView.addView(textureView)
            assertFalse(session.previewView.hasSurface())
        }

        withTimeout(RESULT_TIMEOUT) { isAvailable.await() }

        scenario.onActivity { assertTrue(session.previewView.hasSurface()) }
    }

    @Test
    fun hasSurface_withASurfaceView_isTrueOnceItsSurfaceIsAvailable() = withWatcher { scenario ->
        val isAvailable = CompletableDeferred<Unit>()
        scenario.onActivity { activity ->
            val surfaceView = SurfaceView(activity)
            surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) {
                    isAvailable.complete(Unit)
                }

                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
            })
            session.previewView.addView(surfaceView)
            assertFalse(session.previewView.hasSurface())
        }

        withTimeout(RESULT_TIMEOUT) { isAvailable.await() }

        scenario.onActivity { assertTrue(session.previewView.hasSurface()) }
    }

    @Test
    fun stop_withABlackViewfinder_reportsItBeforeItReturnsAndOnlyOnce() = withWatcher { scenario ->
        scenario.passBlackTime(2.seconds)
        lateinit var reportAtStop: CameraPreviewStartResult
        scenario.onActivity {
            session.watcher.stop()
            reportAtStop = results.tryReceive().getOrThrow()
        }

        scenario.moveToState(Lifecycle.State.CREATED)

        assertEquals(
            CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE,
            assertIs<CameraPreviewStartResult.NotStarted>(reportAtStop).reason,
        )
        assertTrue(results.isEmpty)
    }

    @Test
    fun onBindFailed_opensTheNextConfigurationAtOnceAndKeepsTheCause() = withWatcher { scenario ->
        val cause = IllegalArgumentException("No supported surface combination")

        scenario.onActivity { session.watcher.onBindFailed(cause = cause, isCameraAvailable = true) }

        val result = awaitNotStarted()
        assertEquals(CameraPreviewStartFailureReason.BIND_FAILED, result.reason)
        assertSame(cause, result.cause)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun onBindFailed_withoutTheSelectedCamera_keepsTheConfiguration() = withWatcher { scenario ->
        scenario.onActivity {
            session.watcher.onBindFailed(cause = IllegalArgumentException("No available camera"), isCameraAvailable = false)
        }

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun onBindFailed_withoutAnUnsupportedConfiguration_keepsTheConfiguration() = withWatcher { scenario ->
        scenario.onActivity {
            session.watcher.onBindFailed(cause = IllegalStateException("The camera did not start"), isCameraAvailable = true)
        }

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun onBindFailed_afterTheScreenClosed_doesNotOpenTheCamera() = withWatcher { scenario ->
        scenario.onActivity {
            session.watcher.stop()
            session.watcher.onBindFailed(cause = IllegalArgumentException("Too late"), isCameraAvailable = true)
        }

        assertTrue(results.isEmpty)
        assertEquals(0, session.reopenCount)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    /** Waits until the watcher looked at the viewfinder in two later rounds, so one round is complete. */
    private suspend fun awaitStreamCheck() {
        while (session.streamChecks.tryReceive().isSuccess) Unit
        repeat(STREAM_CHECKS_OF_TWO_ROUNDS) { withTimeout(RESULT_TIMEOUT) { session.streamChecks.receive() } }
    }

    private fun assertKeepsTheConfigurationAfter(type: CameraState.Type, errorCode: Int) = withWatcher { scenario ->
        scenario.passBlackTime(500.milliseconds)
        val error = CameraState.StateError.create(errorCode)
        scenario.onActivity { session.cameraState = CameraState.create(type, error) }

        scenario.passBlackTime(20.seconds)

        assertNull(awaitNotStarted().nextConfiguration)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
        assertEquals(0, session.reopenCount)
        assertTrue(results.isEmpty)
    }

    private suspend fun ActivityScenario<ComponentActivity>.refuseSession(cause: Throwable) {
        val error = CameraState.StateError.create(CameraState.ERROR_STREAM_CONFIG, cause)
        onActivity { session.cameraState = CameraState.create(CameraState.Type.OPEN, error) }
        passBlackTime(100.milliseconds)
    }

    private suspend fun ActivityScenario<ComponentActivity>.refuseSessionThreeTimes(cause: Throwable) {
        refuseSession(cause)
        passBlackTime(1.seconds)
        refuseSession(cause)
        passBlackTime(3.seconds)
        refuseSession(cause)
    }

    /** The first black opening is tried again with the same configuration, so the change comes 3 seconds later. */
    private suspend fun ActivityScenario<ComponentActivity>.passBlackTimeUntilTheConfigurationChanges() {
        passBlackTime(5.seconds)
        passBlackTime(3.seconds)
    }

    private suspend fun awaitStarted(): CameraPreviewStartResult.Started =
        assertIs<CameraPreviewStartResult.Started>(withTimeout(RESULT_TIMEOUT) { results.receive() })

    private suspend fun awaitNotStarted(): CameraPreviewStartResult.NotStarted =
        assertIs<CameraPreviewStartResult.NotStarted>(withTimeout(RESULT_TIMEOUT) { results.receive() })

    /** Moves the time in steps and waits for the watcher to see each one, because it leaves out the rest of a long gap. */
    private suspend fun ActivityScenario<ComponentActivity>.passBlackTime(duration: Duration) {
        var remaining = duration
        while (remaining > Duration.ZERO) {
            val step = minOf(remaining, TIME_STEP)
            onActivity {
                while (session.checks.tryReceive().isSuccess) Unit
                timeSource += step
            }
            withTimeout(RESULT_TIMEOUT) { session.checks.receive() }
            // The check itself has to end before the next step.
            onActivity { }
            remaining -= step
        }
    }

    private fun withWatcher(test: suspend (ActivityScenario<ComponentActivity>) -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val previewView = PreviewView(activity)
                val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
                activity.setContentView(previewView, FrameLayout.LayoutParams(matchParent, matchParent))
                session.previewView = previewView
                session.watcher = PreviewStartWatcher(
                    lifecycleOwner = activity,
                    progress = progress,
                    session = session,
                    onResult = { result ->
                        results.trySend(result)
                        session.onReport()
                    },
                    timeSource = timeSource,
                )
                session.watcher.watch(previewView)
            }
            runBlocking { test(scenario) }
        }
    }

    private class FakeSession : PreviewStartWatcher.Session {
        lateinit var watcher: PreviewStartWatcher
        lateinit var previewView: PreviewView
        var onReport: () -> Unit = {}
        val checks = Channel<Unit>(Channel.UNLIMITED)

        @Volatile
        var reopenCount = 0
            private set

        @Volatile
        var isStreaming = false

        @Volatile
        var hasSurface = true

        override var canVendorExtensionBeTheCause = false

        override var view = "BACK"

        override var cameraState: CameraState? = CameraState.create(CameraState.Type.OPEN)
            get() {
                checks.trySend(Unit)
                return field
            }

        val streamChecks = Channel<Unit>(Channel.UNLIMITED)

        override fun isStreaming(previewView: PreviewView): Boolean {
            streamChecks.trySend(Unit)
            return isStreaming
        }

        override fun hasSurface(previewView: PreviewView): Boolean = hasSurface

        override fun details(): Map<String, String> = emptyMap()

        override fun reopen() {
            reopenCount++
            watcher.watch(previewView)
        }
    }

    private companion object {
        val RESULT_TIMEOUT = 10.seconds
        const val STREAM_CHECKS_OF_TWO_ROUNDS = 6
        val TIME_STEP = 500.milliseconds
    }
}
