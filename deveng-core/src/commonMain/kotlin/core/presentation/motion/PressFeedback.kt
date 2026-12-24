package core.presentation.motion

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import core.presentation.haptics.TapHapticIndication
import core.presentation.haptics.withoutTapHaptic
import core.util.rememberDebouncedClick

private const val PRESSED_ALPHA = 0.7f
private val DIM_LAYER_MARGIN = 32.dp

/**
 * How pressable elements answer a press. The default changes nothing.
 *
 * @param pressedScale Scale of the element while it is pressed. 1 keeps the full size.
 * @param isHapticEnabled Whether a completed tap plays the light tap haptic. A press held for a long press, or up to
 * 100 ms less, stays silent, even when it ends in a click.
 */
@Immutable
data class PressFeedback(
    val pressedScale: Float = 1f,
    val isHapticEnabled: Boolean = false
)

/**
 * The [PressFeedback] of the current theme. Provide it with [ProvidePressFeedback], which also adds the haptic
 * to every clickable that uses the default indication.
 */
val LocalPressFeedback = compositionLocalOf { PressFeedback() }

/**
 * Gives the same press feedback to every pressable element in [content]. [pressClickable], CustomButton and
 * CustomIconButton shrink while pressed. When the haptic is enabled, it plays for them and for every other clickable
 * that uses the default [LocalIndication]. Call it inside the theme, because MaterialTheme sets its own indication.
 *
 * @param pressFeedback Scale and haptic of a press.
 * @param content The composable content that uses the feedback.
 */
@Composable
fun ProvidePressFeedback(
    pressFeedback: PressFeedback,
    content: @Composable () -> Unit
) {
    // An outer ProvidePressFeedback already added its haptic, and this one replaces it.
    val themeIndication = LocalIndication.current.withoutTapHaptic()
    val indication = remember(themeIndication, pressFeedback.isHapticEnabled) {
        if (pressFeedback.isHapticEnabled && themeIndication is IndicationNodeFactory) {
            TapHapticIndication(visualIndication = themeIndication)
        } else {
            themeIndication
        }
    }

    CompositionLocalProvider(
        LocalPressFeedback provides pressFeedback,
        LocalIndication provides indication,
        content = content
    )
}

/**
 * A clickable whose whole element, background and border included, shrinks while pressed as [LocalPressFeedback] says.
 * Put it before the background, border and content padding. The touch area keeps its full size while the element shrinks.
 *
 * @param shape Shape that clips the element and its press highlight. Pass null for an element with a shadow or with
 * content outside its bounds: nothing is clipped. Such an element shows the press highlight only when
 * [PressFeedback.pressedScale] is 1. Otherwise it shrinks, or dims while [LocalReduceMotion] is on.
 * @param enabled Whether the element reacts to presses.
 * @param role Kind of element for accessibility services.
 * @param debounceMillis Minimum gap between two accepted clicks. 0 accepts every click. A tap inside the gap still
 * gives the press feedback.
 * @param onLongClick Callback invoked on a long press.
 * @param onClick Callback invoked on a click.
 */
@Composable
fun Modifier.pressClickable(
    shape: Shape? = null,
    enabled: Boolean = true,
    role: Role? = null,
    debounceMillis: Long = 0L,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val pressFeedback = LocalPressFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val debouncedClick = rememberDebouncedClick(debounceMillis = debounceMillis, onClick = onClick)

    val pressable = this
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onLongClick = onLongClick,
            onClick = debouncedClick
        )
        .pressScale(interactionSource = interactionSource, pressedScale = pressFeedback.pressedScale)

    if (shape != null) {
        return pressable
            .clip(shape)
            .indication(interactionSource = interactionSource, indication = LocalIndication.current)
    }

    if (pressFeedback.pressedScale == 1f) {
        return pressable.indication(interactionSource = interactionSource, indication = LocalIndication.current)
    }

    val tapHaptic = if (pressFeedback.isHapticEnabled) TapHapticIndication() else null
    return pressable
        .pressDim(interactionSource = interactionSource, isDimEnabled = LocalReduceMotion.current)
        .indication(interactionSource = interactionSource, indication = tapHaptic)
}

/**
 * Gives a component that has its own clickable, such as a Material button, the feedback of [LocalPressFeedback]: its
 * drawing shrinks while pressed, so the touch area stays the same, and a completed tap plays the haptic.
 *
 * @param interactionSource Interaction source of the component's clickable.
 * @param isEnabled Pass false while the component ignores clicks.
 */
@Composable
fun Modifier.pressFeedback(
    interactionSource: InteractionSource,
    isEnabled: Boolean = true
): Modifier {
    val pressFeedback = if (isEnabled) LocalPressFeedback.current else PressFeedback()
    val tapHaptic = if (pressFeedback.isHapticEnabled) TapHapticIndication() else null
    return this
        .pressDrawScale(interactionSource = interactionSource, pressedScale = pressFeedback.pressedScale)
        .indication(interactionSource = interactionSource, indication = tapHaptic)
}

@Composable
private fun Modifier.pressDim(
    interactionSource: InteractionSource,
    isDimEnabled: Boolean
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    if (!isPressed || !isDimEnabled) return this
    return drawWithContent {
        // Modifier.alpha would cut off a shadow outside the element's bounds, so the dimmed layer is larger.
        val layerBounds = size.toRect().inflate(DIM_LAYER_MARGIN.toPx())
        drawContext.canvas.withSaveLayer(bounds = layerBounds, paint = Paint().apply { alpha = PRESSED_ALPHA }) {
            drawContent()
        }
    }
}
