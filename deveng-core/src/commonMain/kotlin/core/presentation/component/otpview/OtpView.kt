package core.presentation.component.otpview

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import core.presentation.theme.LocalComponentTheme
import core.util.EMPTY
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * A code input with one box per character.
 *
 * A long press on a box opens the platform text menu with "Paste". The pasted text replaces the whole code, after
 * leading and trailing white space is removed, and follows the same character and length rules as typing.
 * A keyboard shortcut paste of a whole code into the focused field replaces the typed characters in the same way.
 *
 * @param modifier Modifier for the hidden text field that receives the keyboard input.
 * @param otpDigits The code typed so far, shown one character per box.
 * @param isError When true, the boxes use the error border and text colors.
 * @param onDigitChanged Called with the whole new code after typing, deleting or pasting.
 * @param otpSize Number of boxes.
 * @param textStyle Text style of the hidden text field. It has no visible effect; the boxes use [OtpViewTheme.textStyle].
 * @param requestFocusOnFirstDisplay When true, the field takes focus and opens the keyboard when first shown.
 * @param allowLetters When false (default), only digits are accepted and a numeric keyboard is shown.
 *   When true, only letters and digits ([Char.isLetterOrDigit]) are accepted, a text keyboard is shown,
 *   and letters are normalized to uppercase ([Char.uppercaseChar]) before [onDigitChanged].
 *   Invalid characters are rejected the same way in both modes (callback is not invoked and the typed code is kept).
 * @param onDone Called when the keyboard's done action (or Enter) is used on the focused field.
 */
@Suppress("DEPRECATION")
@Composable
fun OtpView(
    modifier: Modifier = Modifier,
    otpDigits: String,
    isError: Boolean = false,
    onDigitChanged: (String) -> Unit,
    otpSize: OtpSize = OtpSize.SIX,
    textStyle: TextStyle? = null,
    requestFocusOnFirstDisplay: Boolean = true,
    allowLetters: Boolean = false,
    onDone: (() -> Unit)? = null
) {
    val componentTheme = LocalComponentTheme.current
    val otpViewTheme = componentTheme.otpView

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (requestFocusOnFirstDisplay) {
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(otpDigits) {
        if (otpDigits.length == otpSize.size) {
            // Clearing the focus here would move it to the first focusable element of the screen on Android when
            // the keyboard is in hardware-key mode, so a following Enter would press that element instead of onDone.
            keyboardController?.hide()
        }
    }

    val focusManager = LocalFocusManager.current

    val fieldState = remember { OtpFieldState(otpDigits) }
    SideEffect { fieldState.sync(otpDigits) }

    val textToolbar = LocalTextToolbar.current
    // LocalClipboard, the replacement of LocalClipboardManager, cannot read plain text from common code.
    val clipboardManager = LocalClipboardManager.current
    var digitRowBounds by remember { mutableStateOf(Rect.Zero) }
    DisposableEffect(textToolbar) {
        onDispose { textToolbar.hide() }
    }

    val onPasteRequested: () -> Unit = {
        textToolbar.hide()
        fieldState.acceptClipboard(
            clipboardText = clipboardManager.getText()?.text,
            length = otpSize.size,
            allowLetters = allowLetters
        )?.let(onDigitChanged)
    }

    Column {
        Row(
            modifier = Modifier.onGloballyPositioned { coordinates -> digitRowBounds = coordinates.boundsInRoot() },
            horizontalArrangement = Arrangement.spacedBy(otpViewTheme.digitSpacing)
        ) {
            repeat(otpSize.size) { index ->
                val char = otpDigits.getOrNull(index)?.toString() ?: String.EMPTY
                OtpDigitBox(
                    modifier = Modifier.weight(1f),
                    value = char,
                    isError = isError,
                    isFocused = index == otpDigits.length,
                    onDigitClick = {
                        textToolbar.hide()
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    },
                    onDigitLongClick = {
                        textToolbar.showMenu(rect = digitRowBounds, onPasteRequested = onPasteRequested)
                    }
                )
            }
        }

        BasicTextField(
            value = TextFieldValue(
                text = fieldState.text,
                selection = TextRange(fieldState.text.length),
                composition = fieldState.composition
            ),
            onValueChange = { newValue ->
                fieldState.acceptInput(
                    newText = newValue.text,
                    newComposition = newValue.composition,
                    length = otpSize.size,
                    allowLetters = allowLetters
                )?.let { code ->
                    textToolbar.hide()
                    onDigitChanged(code)
                }
            },
            modifier = modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester)
                .pointerInput(Unit) { detectTapGestures(onTap = {}) },
            textStyle = textStyle ?: TextStyle.Default,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (allowLetters) KeyboardType.Text else KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onDone?.invoke()
                }
            ),
            singleLine = true
        )
    }
}

@Preview
@Composable
fun OtpViewPreview() {
    AppTheme {
        BoxWithConstraints(
            modifier = Modifier.offset(y = 100.dp),
            contentAlignment = Alignment.Center
        ) {
            OtpView(
                modifier = Modifier,
                otpDigits = String.EMPTY,
                onDigitChanged = {}
            )
        }
    }
}
