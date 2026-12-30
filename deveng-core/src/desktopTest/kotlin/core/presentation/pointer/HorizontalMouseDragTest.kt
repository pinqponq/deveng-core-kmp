package core.presentation.pointer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class HorizontalMouseDragTest {

    private val scrollState = ScrollState(initial = 0)
    private var clickCount = 0

    @Test
    fun dragWithMouse_towardStart_scrollsForwardWithoutClickingTheItem() = runComposeUiTest {
        setStrip()

        dragWithMouse(deltaX = -DRAG_DISTANCE_PX)

        assertTrue(actual = scrollState.value > 0, message = "The strip did not scroll")
        assertEquals(expected = 0, actual = clickCount)
    }

    @Test
    fun dragWithMouse_inRightToLeftLayout_scrollsForwardWhenDraggedTowardTheRight() = runComposeUiTest {
        setStrip(layoutDirection = LayoutDirection.Rtl)

        dragWithMouse(deltaX = DRAG_DISTANCE_PX)

        assertTrue(actual = scrollState.value > 0, message = "The strip did not scroll")
    }

    @Test
    fun dragWithMouse_whileAFlingRuns_stopsTheFling() = runComposeUiTest {
        setStrip()
        mainClock.autoAdvance = false
        onNodeWithTag(testTag = STRIP_TAG).performMouseInput { drag(deltaX = -DRAG_DISTANCE_PX) }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertTrue(actual = scrollState.isScrollInProgress, message = "The fling did not start")

        onNodeWithTag(testTag = STRIP_TAG).performMouseInput {
            press()
            moveBy(delta = Offset(x = DRAG_DISTANCE_PX, y = 0f))
        }
        mainClock.advanceTimeByFrame()

        assertFalse(actual = scrollState.isScrollInProgress, message = "The fling kept running during the drag")
    }

    @Test
    fun dragWithMouse_acrossAPager_settlesOnTheNextPage() = runComposeUiTest {
        lateinit var pagerState: PagerState
        setContent {
            pagerState = rememberPagerState(pageCount = { ITEM_COUNT })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .testTag(tag = STRIP_TAG)
                    .size(size = 200.dp)
                    .horizontalMouseDrag(
                        scrollableState = pagerState,
                        flingBehavior = PagerDefaults.flingBehavior(state = pagerState)
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize())
            }
        }

        dragWithMouse(deltaX = -DRAG_DISTANCE_PX)

        assertEquals(expected = 1, actual = pagerState.currentPage)
        assertEquals(expected = 0f, actual = pagerState.currentPageOffsetFraction)
    }

    @Test
    fun dragWithFinger_onMouseDraggableRow_scrollsAsFarAsAPlainRow() = runComposeUiTest {
        val plainScrollState = ScrollState(initial = 0)
        setContent {
            Column(modifier = Modifier.width(width = 200.dp)) {
                Strip(modifier = Modifier.testTag(tag = STRIP_TAG).mouseDraggableHorizontalScroll(scrollState = scrollState))

                Strip(modifier = Modifier.testTag(tag = PLAIN_STRIP_TAG).horizontalScroll(state = plainScrollState))
            }
        }

        listOf(STRIP_TAG, PLAIN_STRIP_TAG).forEach { tag ->
            onNodeWithTag(testTag = tag).performTouchInput { swipeLeft() }
            waitForIdle()
        }

        assertTrue(actual = plainScrollState.value > 0, message = "The plain row did not scroll")
        assertEquals(expected = plainScrollState.value, actual = scrollState.value)
    }

    @Test
    fun clickWithMouse_withoutMoving_clicksTheItemAndDoesNotScroll() = runComposeUiTest {
        setStrip()

        onNodeWithTag(testTag = STRIP_TAG).performMouseInput { click(position = Offset(x = 20f, y = 20f)) }
        waitForIdle()

        assertEquals(expected = 1, actual = clickCount)
        assertEquals(expected = 0, actual = scrollState.value)
    }

    private fun ComposeUiTest.setStrip(layoutDirection: LayoutDirection = LayoutDirection.Ltr) = setContent {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            Box(modifier = Modifier.width(width = 200.dp)) {
                Strip(modifier = Modifier.testTag(tag = STRIP_TAG).mouseDraggableHorizontalScroll(scrollState = scrollState))
            }
        }
    }

    @Composable
    private fun Strip(modifier: Modifier) {
        Row(modifier = modifier) {
            repeat(times = ITEM_COUNT) {
                Box(modifier = Modifier.size(size = 100.dp).clickable { clickCount++ })
            }
        }
    }

    private fun ComposeUiTest.dragWithMouse(deltaX: Float) {
        onNodeWithTag(testTag = STRIP_TAG).performMouseInput {
            drag(deltaX = deltaX)
        }
        waitForIdle()
    }

    private fun MouseInjectionScope.drag(deltaX: Float) {
        moveTo(position = center)
        press()
        repeat(times = DRAG_STEP_COUNT) { moveBy(delta = Offset(x = deltaX / DRAG_STEP_COUNT, y = 0f)) }
        release()
    }

    private companion object {
        const val STRIP_TAG = "strip"
        const val PLAIN_STRIP_TAG = "plain_strip"
        const val ITEM_COUNT = 10
        const val DRAG_DISTANCE_PX = 90f
        const val DRAG_STEP_COUNT = 9
    }
}
