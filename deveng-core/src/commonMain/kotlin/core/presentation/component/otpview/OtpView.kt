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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
 * @param allowLetters When false (default), only digits are accepted and a numeric keyboard is shown.
 *   When true, only letters and digits ([Char.isLetterOrDigit]) are accepted, a text keyboard is shown,
 *   and letters are normalized to uppercase ([Char.uppercaseChar]) before [onDigitChanged].
 *   Invalid characters are rejected the same way in both modes (callback is not invoked and the typed code is kept).
 *
 * A long press on a box opens the platform text menu with "Paste". The pasted text replaces the whole code, after
 * leading and trailing white space is removed, and follows the same character and length rules as typing.
 * A keyboard shortcut paste of a whole code into the focused field replaces the typed characters in the same way.
 *
 * @param onDone Called when the keyboard's done action (or Enter) is used on the focused field.
 */
// LocalClipboard, the replacement of LocalClipboardManager, cannot read plain text from common code.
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

    val focusManager = LocalFocusManager.current
    LaunchedEffect(otpDigits) {
        if (otpDigits.length == otpSize.size) {
            focusManager.clearFocus()
        }
    }

    // The field keeps its own text while focused, so a late echo of otpDigits cannot undo fast typing.
    var fieldText by remember { mutableStateOf(otpDigits) }
    var isFieldFocused by remember { mutableStateOf(false) }
    if ((!isFieldFocused || otpDigits.isEmpty()) && fieldText != otpDigits) {
        fieldText = otpDigits
    }

    val textToolbar = LocalTextToolbar.current
    val clipboardManager = LocalClipboardManager.current
    var digitRowBounds by remember { mutableStateOf(Rect.Zero) }
    DisposableEffect(textToolbar) {
        onDispose { textToolbar.hide() }
    }

    val pasteCode: () -> Unit = {
        textToolbar.hide()
        otpCodeFromClipboard(
            clipboardText = clipboardManager.getText()?.text,
            length = otpSize.size,
            allowLetters = allowLetters
        )?.let { code ->
            fieldText = code
            onDigitChanged(code)
        }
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
                        textToolbar.showMenu(rect = digitRowBounds, onPasteRequested = pasteCode)
                    }
                )
            }
        }

        BasicTextField(
            value = TextFieldValue(text = fieldText, selection = TextRange(fieldText.length)),
            onValueChange = { newValue ->
                val code = otpCodeFromInput(
                    previousText = fieldText,
                    newText = newValue.text,
                    length = otpSize.size,
                    allowLetters = allowLetters
                )
                if (code != null && code != fieldText) {
                    textToolbar.hide()
                    fieldText = code
                    onDigitChanged(code)
                }
            },
            modifier = modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester)
                .onFocusChanged { focusState -> isFieldFocused = focusState.isFocused }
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

private fun normalizeOtpInput(text: String, maxLength: Int, allowLetters: Boolean): String? {
    val isAllowedCharacter: (Char) -> Boolean =
        if (allowLetters) Char::isLetterOrDigit else Char::isDigit
    if (text.length > maxLength || !text.all(isAllowedCharacter)) return null

    return text.map { character -> character.uppercaseChar() }.joinToString(separator = "")
}

private fun otpCodeFromClipboard(clipboardText: String?, length: Int, allowLetters: Boolean): String? =
    normalizeOtpInput(text = clipboardText.orEmpty().trim(), maxLength = length, allowLetters = allowLetters)
        ?.takeIf { code -> code.isNotEmpty() }

// A keyboard shortcut paste inserts the clipboard text after the typed characters; a whole code replaces them.
private fun otpCodeFromInput(previousText: String, newText: String, length: Int, allowLetters: Boolean): String? {
    val insertedText = newText.removePrefix(previousText)
    val insertedCode = otpCodeFromClipboard(clipboardText = insertedText, length = length, allowLetters = allowLetters)
    if (insertedCode?.length == length) return insertedCode

    return normalizeOtpInput(text = newText, maxLength = length, allowLetters = allowLetters)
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
