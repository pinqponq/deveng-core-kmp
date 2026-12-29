package core.presentation.component.keyboard

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

private const val REPEAT_INTERVAL_MILLIS = 75L

/**
 * Invokes [onRepeat] after a long press and then again and again, until the finger goes up or leaves the key. The release
 * after a repeat is consumed before the click handling of the key sees it, so that it is not one more click.
 */
@Composable
internal fun Modifier.repeatWhileHeld(onRepeat: () -> Unit): Modifier {
    val currentOnRepeat by rememberUpdatedState(onRepeat)

    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var isHeld = isHeldAfter(timeoutMillis = viewConfiguration.longPressTimeoutMillis)

            while (isHeld) {
                currentOnRepeat()
                isHeld = isHeldAfter(timeoutMillis = REPEAT_INTERVAL_MILLIS, isReleaseConsumed = true)
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.isHeldAfter(
    timeoutMillis: Long,
    isReleaseConsumed: Boolean = false
): Boolean = withTimeoutOrNull(timeoutMillis) {
    val release = waitForUpOrCancellation(pass = PointerEventPass.Initial)

    if (isReleaseConsumed) {
        release?.consume()
    }

    false
} ?: true
