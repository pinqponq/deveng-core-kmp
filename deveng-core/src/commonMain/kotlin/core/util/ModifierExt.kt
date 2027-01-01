package core.util

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import core.presentation.haptics.withoutTapHaptic
import core.presentation.motion.MotionDefaults
import kotlinx.coroutines.coroutineScope

fun Modifier.debouncedCombinedClickable(
    debounceMillis: Long = MotionDefaults.CLICK_DEBOUNCE_MILLIS,
    isDebounce: Boolean = true,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    shape: Shape? = null,
    onClick: () -> Unit
): Modifier = composed {
    debouncedCombinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        debounceMillis = debounceMillis,
        isDebounce = isDebounce,
        enabled = enabled,
        onLongClick = onLongClick,
        shape = shape,
        onClick = onClick
    )
}

internal fun Modifier.debouncedCombinedClickable(
    interactionSource: MutableInteractionSource,
    isTapHapticAllowed: Boolean = true,
    debounceMillis: Long = MotionDefaults.CLICK_DEBOUNCE_MILLIS,
    isDebounce: Boolean = true,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    shape: Shape? = null,
    onClick: () -> Unit
): Modifier = composed {
    val longLatest by rememberUpdatedState(onLongClick)
    val debouncedClick = rememberDebouncedClick(
        debounceMillis = if (isDebounce) debounceMillis else 0L,
        onClick = onClick
    )
    val themeIndication = LocalIndication.current

    val modifierWithClip = if (shape != null) {
        this.clip(shape)
    } else {
        this
    }

    modifierWithClip.combinedClickable(
        interactionSource = interactionSource,
        indication = if (isTapHapticAllowed) themeIndication else themeIndication.withoutTapHaptic(),
        enabled = enabled,
        onClick = debouncedClick,
        onLongClick = onLongClick?.let { { longLatest?.invoke() } }
    )
}

fun Modifier.disableSplitMotionEvents() =
    pointerInput(Unit) {
        coroutineScope {
            var currentId: Long = -1L
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { pointerInfo ->
                        when {
                            pointerInfo.pressed && currentId == -1L -> currentId =
                                pointerInfo.id.value

                            pointerInfo.pressed.not() && currentId == pointerInfo.id.value -> currentId =
                                -1

                            pointerInfo.id.value != currentId && currentId != -1L -> pointerInfo.consume()
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

@Composable
fun Modifier.ifTrue(
    condition: Boolean,
    block: @Composable Modifier.() -> Modifier
): Modifier = if (condition) block() else this