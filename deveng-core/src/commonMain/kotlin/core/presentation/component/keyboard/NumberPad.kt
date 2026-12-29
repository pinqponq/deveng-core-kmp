package core.presentation.component.keyboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import core.presentation.theme.AppTheme
import core.presentation.theme.KeyboardTheme
import core.presentation.theme.LocalComponentTheme
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_content_description_delete_last_digit
import global.deveng.deveng_core.generated.resources.shared_ic_backspace
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * On-screen keys 0 to 9 and a delete key, for typing a code or a PIN without the system keyboard.
 *
 * The pad keeps no text: the caller adds the digit or removes the last one. The digits keep their order in
 * right-to-left languages, as on a phone keypad. Colors, shape and sizes come from [theme]. For letters, use
 * [CustomKeyboard].
 *
 * @param onDigitClick Callback invoked with the digit, 0 to 9, when its key is clicked.
 * @param onDeleteClick Callback invoked when the delete key is clicked, and again and again while it is held.
 * @param modifier Modifier to be applied to the pad.
 * @param isEnabled Whether the keys can be clicked.
 * @param deleteKeyDescription Name of the delete key for screen readers.
 * @param deleteKeyIcon Icon of the delete key.
 * @param theme Look of this pad, when it must be different from `ComponentTheme.keyboard`.
 */
@Composable
fun NumberPad(
    onDigitClick: (digit: Int) -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    deleteKeyDescription: String = stringResource(Res.string.shared_content_description_delete_last_digit),
    deleteKeyIcon: DrawableResource = Res.drawable.shared_ic_backspace,
    theme: KeyboardTheme = LocalComponentTheme.current.keyboard
) {
    CustomKeyboard(
        layout = KeyboardLayout.Digits,
        onLayoutChange = {},
        onCharacterClick = { character -> onDigitClick(character.digitToInt()) },
        onDeleteClick = onDeleteClick,
        modifier = modifier,
        layouts = listOf(KeyboardLayout.Digits),
        isEnabled = isEnabled,
        deleteKeyDescription = deleteKeyDescription,
        deleteKeyIcon = deleteKeyIcon,
        theme = theme
    )
}

@Preview
@Composable
private fun NumberPadPreview() {
    AppTheme {
        NumberPad(onDigitClick = {}, onDeleteClick = {})
    }
}

@Preview
@Composable
private fun NumberPadDisabledPreview() {
    AppTheme {
        NumberPad(onDigitClick = {}, onDeleteClick = {}, isEnabled = false)
    }
}
