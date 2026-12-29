package core.presentation.component.keyboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import core.presentation.component.Slot
import core.presentation.theme.KeyboardTheme
import core.util.ifTrue
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

private const val PRESSED_COLOR_FADE_MILLIS = 250

/** On a background with this luminance, black and white text have the same contrast. */
private const val EQUAL_CONTRAST_LUMINANCE = 0.179f

/**
 * One key of [NumberPad] and [CustomKeyboard]. It has no click debounce, because quick taps on one key are normal
 * while typing a code. The pressed colors fade after the release, so that a quick tap is visible too.
 *
 * @param isActionKey Whether the key uses the action key colors of [theme].
 * @param isRepeatedWhileHeld Whether a long press invokes [onClick] again and again until the release.
 */
@Composable
internal fun KeyboardKey(
    theme: KeyboardTheme,
    isEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActionKey: Boolean = false,
    isRepeatedWhileHeld: Boolean = false,
    content: Slot
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressedFraction = remember { Animatable(initialValue = 0f) }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.filterIsInstance<PressInteraction>().collectLatest { interaction ->
            if (interaction is PressInteraction.Press) {
                pressedFraction.snapTo(targetValue = 1f)
            } else {
                pressedFraction.animateTo(targetValue = 0f, animationSpec = tween(PRESSED_COLOR_FADE_MILLIS))
            }
        }
    }

    val idleKeyColor = if (isActionKey) theme.actionKeyColor.takeOrElse { theme.keyColor } else theme.keyColor
    val idleContentColor = if (isActionKey) {
        theme.actionKeyContentColor.takeOrElse { theme.keyContentColor }
    } else {
        theme.keyContentColor
    }
    val pressedKeyColor = theme.pressedKeyColor.takeOrElse { idleContentColor }
    val pressedContentColor = if (theme.pressedKeyColor.isSpecified && theme.pressedKeyContentColor.isSpecified) {
        theme.pressedKeyContentColor
    } else {
        readableColorOn(background = pressedKeyColor)
    }
    val keyColor = if (isEnabled) {
        lerp(idleKeyColor, pressedKeyColor, pressedFraction.value)
    } else {
        idleKeyColor
    }
    val contentColor = when {
        !isEnabled -> idleContentColor.copy(alpha = theme.disabledContentAlpha)
        pressedFraction.value > 0.5f -> pressedContentColor
        else -> idleContentColor
    }

    Surface(
        modifier = modifier
            .heightIn(min = theme.keyHeight)
            .ifTrue(isRepeatedWhileHeld && isEnabled) { repeatWhileHeld(onRepeat = onClick) }
            .semantics { role = Role.Button },
        enabled = isEnabled,
        shape = theme.keyShape,
        color = keyColor,
        contentColor = contentColor,
        border = theme.keyBorder,
        interactionSource = interactionSource,
        onClick = onClick
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

private fun readableColorOn(background: Color) =
    if (background.luminance() > EQUAL_CONTRAST_LUMINANCE) Color.Black else Color.White
