package core.presentation.component.keyboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.takeOrElse
import core.presentation.theme.AppTheme
import core.presentation.theme.CoreSemiBoldTextStyle
import core.presentation.theme.KeyboardTheme
import core.presentation.theme.LocalComponentTheme
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_content_description_change_keyboard
import global.deveng.deveng_core.generated.resources.shared_content_description_delete_last_character
import global.deveng.deveng_core.generated.resources.shared_content_description_switch_letter_case
import global.deveng.deveng_core.generated.resources.shared_ic_backspace
import global.deveng.deveng_core.generated.resources.shared_ic_shift
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * On-screen keys for typing letters and digits without the system keyboard.
 *
 * The keyboard keeps no text and no mode: the caller adds the character, removes the last one and holds the shown
 * [layout]. The key at the bottom left opens the next one of [layouts]. A layout with `shiftRows` also has a shift key,
 * which stays on until the next click on it. The keyboard has the same height in each layout, so the content above it
 * does not move. The keys keep their order in right-to-left languages. Colors, shape and sizes come from [theme].
 *
 * @param layout The keys that are shown now.
 * @param onLayoutChange Callback invoked with the next layout when the switch key or the shift key is clicked.
 * @param onCharacterClick Callback invoked with the character when its key is clicked.
 * @param onDeleteClick Callback invoked when the delete key is clicked, and again and again while it is held.
 * @param modifier Modifier to be applied to the keyboard.
 * @param layouts Different layouts that the switch key goes through in this order. With one layout there is no switch key.
 * @param isEnabled Whether the keys can be clicked.
 * @param switchKeyDescription What the switch key does, for screen readers. They read it after the label of the key.
 * @param shiftKeyDescription What the shift key does, for screen readers.
 * @param shiftKeyIcon Icon of the shift key.
 * @param deleteKeyDescription Name of the delete key for screen readers.
 * @param deleteKeyIcon Icon of the delete key.
 * @param theme Look of this keyboard, when it must be different from `ComponentTheme.keyboard`.
 */
@Composable
fun CustomKeyboard(
    layout: KeyboardLayout,
    onLayoutChange: (layout: KeyboardLayout) -> Unit,
    onCharacterClick: (character: Char) -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    layouts: List<KeyboardLayout> = listOf(KeyboardLayout.Digits, KeyboardLayout.Letters),
    isEnabled: Boolean = true,
    switchKeyDescription: String = stringResource(Res.string.shared_content_description_change_keyboard),
    shiftKeyDescription: String = stringResource(Res.string.shared_content_description_switch_letter_case),
    shiftKeyIcon: DrawableResource = Res.drawable.shared_ic_shift,
    deleteKeyDescription: String = stringResource(Res.string.shared_content_description_delete_last_character),
    deleteKeyIcon: DrawableResource = Res.drawable.shared_ic_backspace,
    theme: KeyboardTheme = LocalComponentTheme.current.keyboard
) {
    val characterTextStyle = CoreSemiBoldTextStyle().merge(theme.characterTextStyle)
    val switchKeyTextStyle = CoreSemiBoldTextStyle().merge(theme.switchKeyTextStyle)
    val rows = layout.rows
    val shiftedLayout = layout.shiftedLayout
    val isSwitchKeyVisible = layouts.size > 1
    val isShiftKeyVisible = shiftedLayout != null
    val actionKeyCount = if (isSwitchKeyVisible && isShiftKeyVisible) 3 else 2
    val columnCount = maxOf(rows.maxOf { it.length }, rows.last().length + actionKeyCount)
    val keySpacing = if (columnCount < theme.narrowKeyColumnCount) {
        theme.keySpacing
    } else {
        theme.narrowKeySpacing
    }
    val widestCharacterWidth = rememberTextSize(
        texts = (rows + layout.shiftRows).toCharacterTexts(),
        style = characterTextStyle
    ).width
    val keyboardHeight = rememberKeyboardHeight(
        layouts = layouts + layout,
        theme = theme,
        characterTextStyle = characterTextStyle,
        switchKeyTextStyle = switchKeyTextStyle
    )
    val rowHeight = (keyboardHeight - theme.keySpacing * (rows.size - 1)) / rows.size
    val rowModifier = Modifier.fillMaxWidth().height(rowHeight)
    val keyArrangement = Arrangement.spacedBy(keySpacing)

    Column(
        modifier = modifier.height(keyboardHeight),
        verticalArrangement = Arrangement.spacedBy(theme.keySpacing)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            key(layout) {
                rows.dropLast(1).forEach { characters ->
                    val sideWeight = (columnCount - characters.length) / 2f

                    Row(modifier = rowModifier, horizontalArrangement = keyArrangement) {
                        if (sideWeight > 0) {
                            Spacer(modifier = Modifier.weight(sideWeight))
                        }

                        CharacterKeys(
                            characters = characters,
                            textStyle = characterTextStyle,
                            widestCharacterWidth = widestCharacterWidth,
                            theme = theme,
                            isEnabled = isEnabled,
                            onCharacterClick = onCharacterClick
                        )

                        if (sideWeight > 0) {
                            Spacer(modifier = Modifier.weight(sideWeight))
                        }
                    }
                }
            }

            Row(modifier = rowModifier, horizontalArrangement = keyArrangement) {
                val actionKeyWeight = (columnCount - rows.last().length) / actionKeyCount.toFloat()

                if (isSwitchKeyVisible) {
                    val layoutIndex = layouts.indexOfFirst { it == layout || it == shiftedLayout }
                    val nextLayout = layouts[(layoutIndex + 1) % layouts.size]

                    KeyboardKey(
                        modifier = Modifier.weight(actionKeyWeight).fillMaxHeight(),
                        theme = theme,
                        isActionKey = true,
                        isEnabled = isEnabled,
                        onClick = { onLayoutChange(nextLayout) }
                    ) {
                        KeyboardKeyText(
                            text = nextLayout.label,
                            style = switchKeyTextStyle,
                            description = "${nextLayout.label}, $switchKeyDescription"
                        )
                    }
                }

                if (shiftedLayout != null) {
                    KeyboardKey(
                        modifier = Modifier.weight(actionKeyWeight).fillMaxHeight(),
                        theme = theme,
                        isActionKey = true,
                        isEnabled = isEnabled,
                        onClick = { onLayoutChange(shiftedLayout) }
                    ) {
                        Icon(
                            painter = painterResource(shiftKeyIcon),
                            contentDescription = shiftKeyDescription
                        )
                    }
                }

                if (!isSwitchKeyVisible && !isShiftKeyVisible) {
                    Spacer(modifier = Modifier.weight(actionKeyWeight))
                }

                key(layout) {
                    CharacterKeys(
                        characters = rows.last(),
                        textStyle = characterTextStyle,
                        widestCharacterWidth = widestCharacterWidth,
                        theme = theme,
                        isEnabled = isEnabled,
                        onCharacterClick = onCharacterClick
                    )
                }

                KeyboardKey(
                    modifier = Modifier.weight(actionKeyWeight).fillMaxHeight(),
                    theme = theme,
                    isActionKey = true,
                    isEnabled = isEnabled,
                    isRepeatedWhileHeld = true,
                    onClick = onDeleteClick
                ) {
                    Icon(
                        painter = painterResource(deleteKeyIcon),
                        contentDescription = deleteKeyDescription
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.CharacterKeys(
    characters: String,
    textStyle: TextStyle,
    widestCharacterWidth: Int,
    theme: KeyboardTheme,
    isEnabled: Boolean,
    onCharacterClick: (character: Char) -> Unit
) {
    characters.forEach { character ->
        KeyboardKey(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            theme = theme,
            isEnabled = isEnabled,
            onClick = { onCharacterClick(character) }
        ) {
            KeyboardKeyText(text = character.toString(), style = textStyle, widestTextWidth = widestCharacterWidth)
        }
    }
}

/** Height of the highest one of [layouts]. */
@Composable
private fun rememberKeyboardHeight(
    layouts: List<KeyboardLayout>,
    theme: KeyboardTheme,
    characterTextStyle: TextStyle,
    switchKeyTextStyle: TextStyle
): Dp {
    val characterSize = rememberTextSize(
        texts = layouts.flatMap { it.rows + it.shiftRows }.toCharacterTexts(),
        style = characterTextStyle
    )
    val labelSize = rememberTextSize(texts = layouts.map { it.label }, style = switchKeyTextStyle)
    val textHeight = with(LocalDensity.current) { maxOf(characterSize.height, labelSize.height).toDp() }
    val minimumKeyHeight = maxOf(
        theme.keyHeight,
        textHeight,
        LocalMinimumInteractiveComponentSize.current.takeOrElse { 0.dp }
    )
    val highestRowCount = layouts.maxOf { it.rows.size }

    return minimumKeyHeight * highestRowCount + theme.keySpacing * (highestRowCount - 1)
}

/** Width of the widest and height of the highest of [texts], in pixels. */
@Composable
private fun rememberTextSize(texts: List<String>, style: TextStyle): IntSize {
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)

    return remember(texts, style, textMeasurer, LocalDensity.current) {
        val sizes = texts.map { textMeasurer.measure(text = it, style = style, maxLines = 1).size }

        IntSize(width = sizes.maxOf { it.width }, height = sizes.maxOf { it.height })
    }
}

private fun List<String>.toCharacterTexts() = flatMap { row -> row.map { it.toString() } }.distinct()

@Preview
@Composable
private fun CustomKeyboardPreview() {
    var layout by remember { mutableStateOf(KeyboardLayout.Digits) }

    AppTheme {
        CustomKeyboard(
            layout = layout,
            onLayoutChange = { layout = it },
            onCharacterClick = {},
            onDeleteClick = {}
        )
    }
}

@Preview
@Composable
private fun CustomKeyboardLettersPreview() {
    AppTheme {
        CustomKeyboard(
            layout = KeyboardLayout.Letters,
            onLayoutChange = {},
            onCharacterClick = {},
            onDeleteClick = {}
        )
    }
}
