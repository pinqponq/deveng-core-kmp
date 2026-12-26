package core.domain.camera.controller

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraInfo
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
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The preview view has no camera here, so it stays black like on a phone that cannot start the session. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PreviewStartWatcherTest {

    private val results = Channel<CameraPreviewStartResult>(Channel.UNLIMITED)

    @Test
    fun watch_withABlackViewfinder_opensTheCameraWithEveryConfigurationAndThenStops() =
        withWatcher(PreviewStartProgress(blackDurationLimit = 1.seconds), hasVendorExtension = true) { _, session ->
            val first = awaitNotStarted()
            val second = awaitNotStarted()
            val third = awaitNotStarted()

            assertEquals(CameraPreviewStartFailureReason.NO_PICTURE, first.reason)
            assertEquals(
                listOf(
                    CameraSessionConfiguration.FULL to CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION,
                    CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION to CameraSessionConfiguration.BASIC,
                    CameraSessionConfiguration.BASIC to null,
                ),
                listOf(first, second, third).map { result -> result.configuration to result.nextConfiguration },
            )
            assertEquals(2, session.reopenCount)
            assertTrue(third.blackDuration >= 3.seconds)
        }

    @Test
    fun watch_whenTheUserLeavesABlackViewfinder_reportsItWithoutAnotherConfiguration() =
        withWatcher(PreviewStartProgress(blackDurationLimit = 60.seconds)) { scenario, session ->
            waitWithBlackViewfinder(1_200.milliseconds)
            scenario.moveToState(Lifecycle.State.CREATED)

            val result = awaitNotStarted()

            assertEquals(CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE, result.reason)
            assertEquals(null, result.nextConfiguration)
            assertEquals(0, session.reopenCount)
        }

    @Test
    fun stop_withABlackViewfinder_reportsItAtOnceAndOnlyOnce() =
        withWatcher(PreviewStartProgress(blackDurationLimit = 60.seconds)) { scenario, session ->
            waitWithBlackViewfinder(1_200.milliseconds)
            lateinit var reportAtStop: CameraPreviewStartResult
            scenario.onActivity {
                session.watcher.stop()
                reportAtStop = results.tryReceive().getOrThrow()
            }
            scenario.moveToState(Lifecycle.State.CREATED)

            val result = assertIs<CameraPreviewStartResult.NotStarted>(reportAtStop)
            assertEquals(CameraPreviewStartFailureReason.LEFT_BEFORE_PICTURE, result.reason)
            assertTrue(results.isEmpty)
        }

    @Test
    fun stop_rightAfterTheCameraOpened_reportsNothing() =
        withWatcher(PreviewStartProgress(blackDurationLimit = 60.seconds)) { scenario, session ->
            scenario.onActivity { session.watcher.stop() }

            assertTrue(results.isEmpty)
        }

    @Test
    fun watch_whenBlackVisitsAddUpToTheLimit_opensTheNextConfigurationOnTheNextVisit() =
        withWatcher(PreviewStartProgress(blackDurationLimit = 2.seconds)) { scenario, session ->
            waitWithBlackViewfinder(1_200.milliseconds)
            scenario.moveToState(Lifecycle.State.CREATED)
            assertEquals(null, awaitNotStarted().nextConfiguration)

            scenario.moveToState(Lifecycle.State.RESUMED)
            val second = awaitNotStarted()

            assertEquals(CameraPreviewStartFailureReason.NO_PICTURE, second.reason)
            assertEquals(CameraSessionConfiguration.BASIC, second.nextConfiguration)
            assertTrue(second.blackDuration < 4.seconds)
            assertEquals(1, session.reopenCount)
        }

    @Test
    fun onBindFailed_opensTheNextConfigurationAtOnceAndKeepsTheCause() =
        withWatcher(PreviewStartProgress(blackDurationLimit = 60.seconds)) { scenario, session ->
            val cause = IllegalArgumentException("No supported surface combination")
            scenario.onActivity { session.watcher.onBindFailed(cause) }

            val result = awaitNotStarted()

            assertEquals(CameraPreviewStartFailureReason.BIND_FAILED, result.reason)
            assertSame(cause, result.cause)
            assertEquals(1, session.reopenCount)
        }

    private suspend fun awaitNotStarted(): CameraPreviewStartResult.NotStarted =
        assertIs<CameraPreviewStartResult.NotStarted>(withTimeout(RESULT_TIMEOUT) { results.receive() })

    /** The time itself is what the watcher measures, so there is no signal to wait for. */
    private fun waitWithBlackViewfinder(duration: Duration) = Thread.sleep(duration.inWholeMilliseconds)

    private fun withWatcher(
        progress: PreviewStartProgress,
        hasVendorExtension: Boolean = false,
        test: suspend (ActivityScenario<ComponentActivity>, FakeSession) -> Unit,
    ) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            lateinit var session: FakeSession
            scenario.onActivity { activity ->
                val previewView = PreviewView(activity)
                val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
                activity.setContentView(previewView, FrameLayout.LayoutParams(matchParent, matchParent))
                session = FakeSession(previewView = previewView, canVendorExtensionBeTheCause = hasVendorExtension)
                session.watcher = PreviewStartWatcher(
                    lifecycleOwner = activity,
                    progress = progress,
                    session = session,
                    onResult = { result -> results.trySend(result) },
                )
                session.watcher.watch(previewView)
            }
            runBlocking { test(scenario, session) }
        }
    }

    private class FakeSession(
        private val previewView: PreviewView,
        override val canVendorExtensionBeTheCause: Boolean,
    ) : PreviewStartWatcher.Session {
        lateinit var watcher: PreviewStartWatcher

        @Volatile
        var reopenCount = 0
            private set

        override val cameraInfo: CameraInfo? = null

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
