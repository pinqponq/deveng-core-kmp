package core.presentation.pointer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MouseWheelOverscrollConsumerTest {

    private val containerConnection = OverscrollRecorder()

    @Test
    fun scrollWithWheel_upAtTheTop_doesNotReachTheContainer() = runComposeUiTest {
        setScrolledContent(isWheelOverscrollConsumed = true)

        scrollWheelUpPastTheTop()

        assertEquals(expected = 0f, actual = containerConnection.downwardOverscroll)
    }

    @Test
    fun scrollWithWheel_withoutTheModifier_reachesTheContainer() = runComposeUiTest {
        setScrolledContent(isWheelOverscrollConsumed = false)

        scrollWheelUpPastTheTop()

        assertTrue(actual = containerConnection.downwardOverscroll > 0f, message = "The wheel did not overscroll")
    }

    @Test
    fun scrollWithWheel_downPastTheEnd_reachesTheContainer() = runComposeUiTest {
        setScrolledContent(isWheelOverscrollConsumed = true)

        scrollWheelDownPastTheEnd()

        assertTrue(actual = containerConnection.upwardOverscroll < 0f, message = "The wheel did not reach the container")
    }

    @Test
    fun pullWithFinger_afterTheWheel_reachesTheContainer() = runComposeUiTest {
        setScrolledContent(isWheelOverscrollConsumed = true)
        scrollWheelUpPastTheTop()

        onRoot().performTouchInput { swipeDown() }
        mainClock.advanceTimeByFrame()

        assertTrue(actual = containerConnection.downwardOverscroll > 0f, message = "The pull did not reach the container")
    }

    /** Compose sends the wheel past the top only while a scroll is running, so the content is first scrolled down. */
    private fun ComposeUiTest.scrollWheelUpPastTheTop() {
        onRoot().performMouseInput {
            moveTo(position = center)
            scroll(delta = WHEEL_STEP)
        }
        mainClock.advanceTimeBy(milliseconds = WHEEL_SCROLL_SETTLE_MILLISECONDS)
        repeat(times = WHEEL_STEP_COUNT) {
            onRoot().performMouseInput { scroll(delta = -WHEEL_STEP) }
            mainClock.advanceTimeByFrame()
        }
        mainClock.advanceTimeBy(milliseconds = WHEEL_SCROLL_SETTLE_MILLISECONDS)
    }

    private fun ComposeUiTest.scrollWheelDownPastTheEnd() {
        repeat(times = WHEEL_STEP_COUNT) {
            onRoot().performMouseInput {
                moveTo(position = center)
                scroll(delta = WHEEL_STEP_PAST_THE_END)
            }
            mainClock.advanceTimeByFrame()
        }
        mainClock.advanceTimeBy(milliseconds = WHEEL_SCROLL_SETTLE_MILLISECONDS)
    }

    private fun ComposeUiTest.setScrolledContent(isWheelOverscrollConsumed: Boolean) {
        mainClock.autoAdvance = false
        setContent {
            Box(modifier = Modifier.fillMaxSize().nestedScroll(connection = containerConnection)) {
                val consumer = if (isWheelOverscrollConsumed) Modifier.consumeMouseWheelOverscroll() else Modifier
                Box(modifier = consumer.fillMaxSize().verticalScroll(state = rememberScrollState())) {
                    Spacer(modifier = Modifier.height(height = 5000.dp))
                }
            }
        }
    }

    private class OverscrollRecorder : NestedScrollConnection {
        var downwardOverscroll = 0f
        var upwardOverscroll = 0f

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            downwardOverscroll += available.y.coerceAtLeast(minimumValue = 0f)
            upwardOverscroll += available.y.coerceAtMost(maximumValue = 0f)
            return Offset.Zero
        }
    }

    private companion object {
        const val WHEEL_STEP = 5f
        const val WHEEL_STEP_PAST_THE_END = 100f
        const val WHEEL_STEP_COUNT = 10
        const val WHEEL_SCROLL_SETTLE_MILLISECONDS = 500L
    }
}
