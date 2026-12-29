package core.presentation.component.keyboard

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import core.presentation.theme.AppTheme
import core.presentation.theme.ComponentTheme
import core.presentation.theme.DefaultComponentTheme
import core.presentation.theme.KeyboardTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NumberPadTest {

    private val clickedDigits = mutableListOf<Int>()
    private var deleteClickCount = 0

    @Test
    fun clickEachKey_sendsItsDigit() = runComposeUiTest {
        setNumberPad()

        ALL_DIGITS.forEach { digit -> onNodeWithText(digit.toString()).performClick() }

        assertEquals(ALL_DIGITS, clickedDigits)
        assertEquals(0, deleteClickCount)
    }

    @Test
    fun clickOneKeyInQuickSuccession_sendsEveryClick() = runComposeUiTest {
        mainClock.autoAdvance = false
        setNumberPad()

        repeat(QUICK_CLICK_COUNT) { onNodeWithText("1").performClick() }
        repeat(QUICK_CLICK_COUNT) { onNodeWithContentDescription(DELETE).performClick() }

        assertEquals(List(QUICK_CLICK_COUNT) { 1 }, clickedDigits)
        assertEquals(QUICK_CLICK_COUNT, deleteClickCount)
    }

    @Test
    fun clickKeys_whileDisabled_sendsNothing() = runComposeUiTest {
        setNumberPad(isEnabled = false)

        onNodeWithText("5").assertIsNotEnabled().performClick()
        onNodeWithContentDescription(DELETE).assertIsNotEnabled().performClick()

        assertTrue(clickedDigits.isEmpty())
        assertEquals(0, deleteClickCount)
    }

    @Test
    fun showPad_givesEveryKeyTheButtonRole() = runComposeUiTest {
        setNumberPad()

        ALL_DIGITS.forEach { digit -> onNodeWithText(digit.toString()).assert(IS_BUTTON) }
        onNodeWithContentDescription(DELETE).assert(IS_BUTTON)
    }

    @Test
    fun showPad_inRightToLeftLayout_keepsTheDigitOrder() = runComposeUiTest {
        setNumberPad(layoutDirection = LayoutDirection.Rtl)

        assertTrue(leftOf("1") < leftOf("2"))
        assertTrue(leftOf("2") < leftOf("3"))
    }

    @Test
    fun showPad_withCustomTheme_usesItsKeyHeightAndSpacing() = runComposeUiTest {
        setNumberPad(componentTheme = ComponentTheme(keyboard = CUSTOM_THEME))

        val firstKey = onNodeWithText("1").assertHeightIsEqualTo(CUSTOM_THEME.keyHeight).getUnclippedBoundsInRoot()
        val keyBelow = onNodeWithText("4").getUnclippedBoundsInRoot()

        assertEquals(CUSTOM_THEME.keySpacing.value, (keyBelow.top - firstKey.bottom).value, DP_TOLERANCE)
    }

    @Test
    fun showPad_inRightToLeftLayout_keepsTheStartPaddingOnTheRight() = runComposeUiTest {
        setNumberPad(layoutDirection = LayoutDirection.Rtl, modifier = Modifier.padding(start = START_PADDING))

        val rootRight = onRoot().getUnclippedBoundsInRoot().right
        val padRight = onNodeWithText("3").getUnclippedBoundsInRoot().right

        assertEquals(START_PADDING.value, (rootRight - padRight).value, DP_TOLERANCE)
    }

    @Test
    fun showPad_inVeryLargeFont_growsTheKeysAndKeepsTheRowEven() = runComposeUiTest {
        setNumberPad(fontScale = VERY_LARGE_FONT_SCALE)

        val zeroKey = onNodeWithText("0").getUnclippedBoundsInRoot()
        val deleteKey = onNodeWithContentDescription(DELETE).getUnclippedBoundsInRoot()

        assertTrue(zeroKey.height > DefaultComponentTheme.keyboard.keyHeight)
        assertEquals(zeroKey.height, deleteKey.height)
    }

    @Test
    fun showPad_inTallerSpace_keepsItsKeyHeight() = runComposeUiTest {
        setNumberPad(modifier = Modifier.height(TALL_SPACE))

        onNodeWithText("1").assertHeightIsEqualTo(DefaultComponentTheme.keyboard.keyHeight)
        onNodeWithText("0").assertHeightIsEqualTo(DefaultComponentTheme.keyboard.keyHeight)
    }

    @Test
    fun showDisabledPad_withColorInDigitTextStyle_stillFadesTheDigits() = runComposeUiTest {
        val keyboardTheme = KeyboardTheme(characterTextStyle = TextStyle(color = Color.Red))
        setNumberPad(isEnabled = false, componentTheme = ComponentTheme(keyboard = keyboardTheme))

        assertEquals(
            keyboardTheme.keyContentColor.copy(alpha = keyboardTheme.disabledContentAlpha),
            textColorOf("1")
        )
    }

    @Test
    fun pressKey_withMediumPressedColor_showsBlackText() = runComposeUiTest {
        val keyboardTheme = KeyboardTheme(pressedKeyColor = MEDIUM_GREEN)
        setNumberPad(componentTheme = ComponentTheme(keyboard = keyboardTheme))

        onNodeWithText("1").performTouchInput { down(center) }

        assertEquals(Color.Black, textColorOf("1"))
        onNodeWithText("1").performTouchInput { up() }
        assertEquals(keyboardTheme.keyContentColor, textColorOf("1"))
    }

    private fun ComposeUiTest.textColorOf(text: String): Color {
        val textLayoutResults = mutableListOf<TextLayoutResult>()
        onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(textLayoutResults) }

        return textLayoutResults.single().layoutInput.style.color
    }

    private fun ComposeUiTest.leftOf(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot().left

    private fun ComposeUiTest.setNumberPad(
        isEnabled: Boolean = true,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        componentTheme: ComponentTheme = DefaultComponentTheme,
        modifier: Modifier = Modifier,
        fontScale: Float = 1f
    ) = setContent {
        CompositionLocalProvider(
            LocalLayoutDirection provides layoutDirection,
            LocalDensity provides Density(density = LocalDensity.current.density, fontScale = fontScale)
        ) {
            AppTheme(componentTheme = componentTheme) {
                NumberPad(
                    onDigitClick = { digit -> clickedDigits += digit },
                    onDeleteClick = { deleteClickCount++ },
                    modifier = modifier,
                    isEnabled = isEnabled,
                    deleteKeyDescription = DELETE
                )
            }
        }
    }

    private companion object {
        const val DELETE = "Delete the last digit"
        const val QUICK_CLICK_COUNT = 4
        const val DP_TOLERANCE = 0.5f
        const val VERY_LARGE_FONT_SCALE = 3f
        val START_PADDING = 32.dp
        val MEDIUM_GREEN = Color(0xFF4CAF50)
        val TALL_SPACE = 600.dp
        val ALL_DIGITS = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 0)
        val CUSTOM_THEME = KeyboardTheme(keyHeight = 72.dp, keySpacing = 20.dp)
        val IS_BUTTON = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    }
}
