package core.presentation.pointer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Keeps a mouse wheel that turns up at the top of the content from reaching a pull-to-refresh container above.
 * Set it on an element between the container and the scrolled content. A finger still pulls the container.
 *
 * Compose reports the wheel and a finger with the same [NestedScrollSource], so the last pointer event tells them apart.
 */
@Composable
fun Modifier.consumeMouseWheelOverscroll(): Modifier {
    val connection = remember { MouseWheelOverscrollConnection() }
    return this
        .nestedScroll(connection = connection)
        .pointerInput(connection) {
            awaitPointerEventScope {
                while (true) {
                    when (awaitPointerEvent(pass = PointerEventPass.Initial).type) {
                        PointerEventType.Scroll -> connection.isMouseWheelScrolling = true
                        PointerEventType.Press -> connection.isMouseWheelScrolling = false
                    }
                }
            }
        }
}

private class MouseWheelOverscrollConnection : NestedScrollConnection {
    var isMouseWheelScrolling = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (isMouseWheelScrolling && available.y > 0f) Offset(x = 0f, y = available.y) else Offset.Zero
}
