package core.presentation.component.numberpad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import core.presentation.theme.AppTheme
import core.presentation.theme.CoreSemiBoldTextStyle
import core.presentation.theme.LocalComponentTheme
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_content_description_delete_last_digit
import global.deveng.deveng_core.generated.resources.shared_ic_backspace
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private val DIGIT_ROWS = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))

/**
 * On-screen keys 0 to 9 and a delete key, for typing a code or a PIN without the system keyboard.
 *
 * The pad keeps no text: the caller adds the digit or removes the last one. The digits keep their order in
 * right-to-left languages, as on a phone keypad. Colors, shape and sizes come from `ComponentTheme.numberPad`.
 *
 * @param onDigitClick Callback invoked with the digit, 0 to 9, when its key is clicked.
 * @param onDeleteClick Callback invoked when the delete key is clicked.
 * @param modifier Modifier to be applied to the pad.
 * @param isEnabled Whether the keys can be clicked.
 * @param deleteKeyDescription Name of the delete key for screen readers.
 */
@Composable
fun NumberPad(
    onDigitClick: (digit: Int) -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    deleteKeyDescription: String = stringResource(Res.string.shared_content_description_delete_last_digit)
) {
    val numberPadTheme = LocalComponentTheme.current.numberPad
    val digitTextStyle = CoreSemiBoldTextStyle().merge(numberPadTheme.digitTextStyle)
    val keyArrangement = Arrangement.spacedBy(numberPadTheme.keySpacing)
    val rowModifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)

    Column(modifier = modifier, verticalArrangement = keyArrangement) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            DIGIT_ROWS.forEach { digits ->
                Row(modifier = rowModifier, horizontalArrangement = keyArrangement) {
                    digits.forEach { digit ->
                        NumberPadKey(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            isEnabled = isEnabled,
                            onClick = { onDigitClick(digit) }
                        ) {
                            Text(text = digit.toString(), color = LocalContentColor.current, style = digitTextStyle)
                        }
                    }
                }
            }

            Row(modifier = rowModifier, horizontalArrangement = keyArrangement) {
                Spacer(modifier = Modifier.weight(1f))

                NumberPadKey(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    isEnabled = isEnabled,
                    onClick = { onDigitClick(0) }
                ) {
                    Text(text = "0", color = LocalContentColor.current, style = digitTextStyle)
                }

                NumberPadKey(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    isEnabled = isEnabled,
                    onClick = onDeleteClick
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.shared_ic_backspace),
                        contentDescription = deleteKeyDescription
                    )
                }
            }
        }
    }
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
