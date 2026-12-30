package core.presentation.pointer

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch

/**
 * Lets a mouse drag a horizontal list or pager, which Compose scrolls only by touch and by the horizontal wheel.
 * Touch keeps the scrolling of the list itself. A press that does not move stays a click.
 *
 * @param scrollableState State of the list or pager this modifier is set on, for example a `LazyListState`.
 * @param flingBehavior What happens when the mouse button is released. Pass the snapping behavior of a pager or a
 * snapping list, so that it still ends on an item.
 */
@Composable
fun Modifier.horizontalMouseDrag(
    scrollableState: ScrollableState,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior()
): Modifier {
    val coroutineScope = rememberCoroutineScope()
    val scrollDirection = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f

    return pointerInput(scrollableState, flingBehavior, scrollDirection) {
        awaitEachGesture {
            val pressedPointer = awaitFirstDown(requireUnconsumed = false)
            if (pressedPointer.type != PointerType.Mouse) return@awaitEachGesture

            val dragStart = awaitHorizontalTouchSlopOrCancellation(pointerId = pressedPointer.id) { change, overSlop ->
                change.consume()
                scrollableState.dispatchRawDelta(delta = overSlop * scrollDirection)
            } ?: return@awaitEachGesture

            coroutineScope.launch { scrollableState.stopScroll(scrollPriority = MutatePriority.UserInput) }
            val velocityTracker = VelocityTracker()
            velocityTracker.addPointerInputChange(event = dragStart)
            horizontalDrag(pointerId = dragStart.id) { change ->
                velocityTracker.addPointerInputChange(event = change)
                scrollableState.dispatchRawDelta(delta = change.positionChange().x * scrollDirection)
                change.consume()
            }

            val scrollVelocity = velocityTracker.calculateVelocity().x * scrollDirection
            coroutineScope.launch {
                scrollableState.scroll {
                    with(flingBehavior) { performFling(initialVelocity = scrollVelocity) }
                }
            }
        }
    }
}

/**
 * [horizontalScroll] that a mouse can also drag. For a row that is not lazy.
 *
 * @param scrollState State of the scrolled row.
 */
@Composable
fun Modifier.mouseDraggableHorizontalScroll(scrollState: ScrollState = rememberScrollState()): Modifier = this
    .horizontalMouseDrag(scrollableState = scrollState)
    .horizontalScroll(state = scrollState)
