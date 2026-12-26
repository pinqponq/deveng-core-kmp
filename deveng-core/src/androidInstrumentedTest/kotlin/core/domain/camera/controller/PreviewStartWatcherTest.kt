package core.domain.camera.controller

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraState
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import core.domain.camera.enums.CameraSessionConfiguration
import core.domain.camera.result.CameraPreviewStartFailureReason
import core.domain.camera.result.CameraPreviewStartResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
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

        val notStarted = List(3) {
            scenario.passBlackTime(5.seconds)
            awaitNotStarted()
        }

        assertEquals(List(3) { CameraPreviewStartFailureReason.NO_PICTURE }, notStarted.map { result -> result.reason })
        assertEquals(
            listOf(
                CameraSessionConfiguration.FULL to CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION,
                CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION to CameraSessionConfiguration.BASIC,
                CameraSessionConfiguration.BASIC to null,
            ),
            notStarted.map { result -> result.configuration to result.nextConfiguration },
        )
        assertEquals(2, session.reopenCount)
        assertEquals(15.seconds, notStarted.last().blackDuration)
    }

    @Test
    fun watch_whenTheUserLeavesABlackViewfinder_reportsItWithoutAnotherConfiguration() = withWatcher { scenario ->
        scenario.passBlackTime(2.seconds)
        scenario.awaitCheck()

        scenario.moveToState(Lifecycle.State.CREATED)

        val result = awaitNotStarted()
        assertEquals(CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE, result.reason)
        assertNull(result.nextConfiguration)
        assertEquals(0, session.reopenCount)
    }

    @Test
    fun watch_whenBlackVisitsAddUpToTheLimit_opensTheNextConfigurationOnTheNextVisit() = withWatcher { scenario ->
        repeat(2) {
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.passBlackTime(3.seconds)
            scenario.awaitCheck()
            scenario.moveToState(Lifecycle.State.CREATED)
        }

        assertNull(awaitNotStarted().nextConfiguration)
        val second = awaitNotStarted()
        assertEquals(CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE, second.reason)
        assertEquals(CameraSessionConfiguration.BASIC, second.nextConfiguration)
        assertEquals(3.seconds, second.blackDuration)
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun watch_withManyVeryShortVisits_keepsTheConfiguration() = withWatcher { scenario ->
        repeat(8) {
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.passBlackTime(900.milliseconds)
            scenario.awaitCheck()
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
        scenario.passBlackTime(5.seconds)

        assertEquals(CameraSessionConfiguration.BASIC, awaitNotStarted().nextConfiguration)
    }

    @Test
    fun watch_withASessionError_opensTheNextConfigurationAtOnceAndReportsTheErrorOnlyOnce() = withWatcher { scenario ->
        session.canVendorExtensionBeTheCause = true
        val cause = IllegalStateException("Session configuration failed")
        scenario.onActivity {
            session.cameraState = CameraState.create(
                CameraState.Type.OPEN,
                CameraState.StateError.create(CameraState.ERROR_STREAM_CONFIG, cause),
            )
        }
        scenario.passBlackTime(100.milliseconds)

        val result = awaitNotStarted()
        assertEquals(CameraPreviewStartFailureReason.CAMERA_ERROR, result.reason)
        assertSame(cause, result.cause)
        assertEquals(CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION, result.nextConfiguration)

        scenario.passBlackTime(1.seconds)
        scenario.awaitCheck()
        assertTrue(results.isEmpty)
        assertEquals(1, session.reopenCount)
    }

    @Test
    fun stop_withABlackViewfinder_reportsItBeforeItReturnsAndOnlyOnce() = withWatcher { scenario ->
        scenario.passBlackTime(2.seconds)
        scenario.awaitCheck()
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
    fun onBindFailed_afterTheScreenClosed_doesNotOpenTheCamera() = withWatcher { scenario ->
        scenario.onActivity {
            session.watcher.stop()
            session.watcher.onBindFailed(cause = IllegalStateException("Too late"), isCameraAvailable = true)
        }

        assertTrue(results.isEmpty)
        assertEquals(0, session.reopenCount)
        assertEquals(CameraSessionConfiguration.FULL, progress.configuration)
    }

    private suspend fun awaitNotStarted(): CameraPreviewStartResult.NotStarted =
        assertIs<CameraPreviewStartResult.NotStarted>(withTimeout(RESULT_TIMEOUT) { results.receive() })

    private fun ActivityScenario<ComponentActivity>.passBlackTime(duration: Duration) {
        onActivity { timeSource += duration }
    }

    /** The watcher reads the time only at its checks, and every check reads the camera state. */
    private suspend fun ActivityScenario<ComponentActivity>.awaitCheck() {
        onActivity { while (session.checks.tryReceive().isSuccess) Unit }
        withTimeout(RESULT_TIMEOUT) { session.checks.receive() }
        onActivity { }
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
                    onResult = { result -> results.trySend(result) },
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
        val checks = Channel<Unit>(Channel.UNLIMITED)

        @Volatile
        var reopenCount = 0
            private set

        override var canVendorExtensionBeTheCause = false

        override var cameraState: CameraState? = null
            get() {
                checks.trySend(Unit)
                return field
            }

        override fun details(): Map<String, String> = emptyMap()

        override fun reopen() {
            reopenCount++
            watcher.watch(previewView)
        }
    }

    private companion object {
        val RESULT_TIMEOUT = 10.seconds
    }
}
