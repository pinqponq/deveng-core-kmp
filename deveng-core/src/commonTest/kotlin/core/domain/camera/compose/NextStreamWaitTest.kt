package core.domain.camera.compose

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class NextStreamWaitTest {

    @Test
    fun awaitNextStream_oldStreamStillRuns_waitsForTheNewStream() = runTest {
        val isStreaming = MutableStateFlow(true)
        val wait = launch { isStreaming.awaitNextStream() }
        runCurrent()
        assertFalse(wait.isCompleted)

        isStreaming.value = false
        runCurrent()
        assertFalse(wait.isCompleted)

        isStreaming.value = true
        runCurrent()
        assertTrue(wait.isCompleted)
    }

    @Test
    fun awaitNextStream_oldStreamAlreadyStopped_waitsForTheNewStream() = runTest {
        val isStreaming = MutableStateFlow(false)
        val wait = launch { isStreaming.awaitNextStream() }
        runCurrent()
        assertFalse(wait.isCompleted)

        isStreaming.value = true
        runCurrent()
        assertTrue(wait.isCompleted)
    }

    @Test
    fun awaitNextStream_noNewStream_returnsAfterTheTimeout() = runTest {
        val wait = launch { MutableStateFlow(true).awaitNextStream() }

        advanceTimeBy(2.seconds)
        assertFalse(wait.isCompleted)

        advanceTimeBy(1.milliseconds)
        assertTrue(wait.isCompleted)
    }
}
