package core.presentation.component.keyboard

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import core.presentation.component.keyboard.KeyboardLayout.Companion.CapitalLetters
import core.presentation.component.keyboard.KeyboardLayout.Companion.Digits
import core.presentation.component.keyboard.KeyboardLayout.Companion.Letters
import core.presentation.component.keyboard.KeyboardLayout.Companion.SmallLetters
import core.presentation.theme.AppTheme
import core.presentation.theme.KeyboardTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CustomKeyboardTest {

    private var layout by mutableStateOf(Digits)
    private var typedText = ""
    private var deleteClickCount = 0

    @Test
    fun clickEachKey_ofEachLayout_sendsItsCharacter() = runComposeUiTest {
        setKeyboard()

        listOf(Digits, CapitalLetters, SmallLetters, Letters, Letters.withDigitRow()).forEach { shownLayout ->
            layout = shownLayout
            typedText = ""
            waitForIdle()

            val characters = shownLayout.rows.joinToString(separator = "")
            characters.forEach { character -> onNodeWithText(character.toString()).performClick() }

            assertEquals(characters, typedText)
        }
        assertEquals(0, deleteClickCount)
    }

    @Test
    fun clickSwitchKey_goesThroughTheLayoutsAndBackToTheFirst() = runComposeUiTest {
        setKeyboard(layouts = listOf(Digits, CapitalLetters, SmallLetters))

        onNodeWithContentDescription("ABC, $SWITCH").performClick()
        onNodeWithText("Q").performClick()
        onNodeWithContentDescription("abc, $SWITCH").performClick()
        onNodeWithText("q").performClick()
        onNodeWithContentDescription("123, $SWITCH").performClick()
        onNodeWithText("7").performClick()

        assertEquals("Qq7", typedText)
        assertEquals(Digits, layout)
    }

    @Test
    fun clickShiftKey_switchesBetweenSmallAndCapitalLetters() = runComposeUiTest {
        layout = Letters
        setKeyboard(layouts = listOf(Digits, Letters))

        onNodeWithText("a").performClick()
        onNodeWithContentDescription(SHIFT).performClick()
        onNodeWithText("A").performClick()
        onNodeWithText("B").performClick()
        onNodeWithContentDescription(SHIFT).performClick()
        onNodeWithText("b").performClick()

        assertEquals("aABb", typedText)
        assertEquals(Letters, layout)
    }

    @Test
    fun clickShiftKey_keepsThePlacesOfTheKeys() = runComposeUiTest {
        layout = Letters
        setKeyboard(layouts = listOf(Digits, Letters))
        val boundsOfSmallLetters = listOf("q", "l", "z").map { onNodeWithText(it).getUnclippedBoundsInRoot() }

        onNodeWithContentDescription(SHIFT).performClick()

        assertEquals(
            boundsOfSmallLetters,
            listOf("Q", "L", "Z").map { onNodeWithText(it).getUnclippedBoundsInRoot() }
        )
    }

    @Test
    fun clickShiftKey_keepsTheFocusOnIt() = runComposeUiTest {
        layout = Letters
        setKeyboard(layouts = listOf(Digits, Letters))
        onNodeWithContentDescription(SHIFT).requestFocus()

        onNodeWithContentDescription(SHIFT).performSemanticsAction(SemanticsActions.OnClick)

        onNodeWithText("Q").assertIsDisplayed()
        onNodeWithContentDescription(SHIFT).assertIsFocused()
    }

    @Test
    fun clickSwitchKey_whileShiftIsOn_opensTheNextLayout() = runComposeUiTest {
        layout = Letters
        setKeyboard(layouts = listOf(Letters, Digits))
        onNodeWithContentDescription(SHIFT).performClick()

        onNodeWithContentDescription("123, $SWITCH").performClick()

        assertEquals(Digits, layout)

        onNodeWithContentDescription("ABC, $SWITCH").performClick()

        assertEquals(Letters, layout)
    }

    @Test
    fun clickShiftKey_withADigitRow_keepsTheDigits() = runComposeUiTest {
        layout = Letters.withDigitRow()
        setKeyboard(layouts = listOf(layout))

        onNodeWithContentDescription(SHIFT).performClick()
        onNodeWithText("7").performClick()
        onNodeWithText("K").performClick()

        assertEquals("7K", typedText)
    }

    @Test
    fun showKeyboard_withoutShiftRows_hasNoShiftKey() = runComposeUiTest {
        layout = CapitalLetters
        setKeyboard()

        onNodeWithContentDescription(SHIFT).assertDoesNotExist()
    }

    @Test
    fun showKeyboard_withOneLayout_hasNoSwitchKey() = runComposeUiTest {
        setKeyboard(layouts = listOf(Digits))

        onNodeWithContentDescription("ABC, $SWITCH").assertDoesNotExist()
        onNodeWithContentDescription("123, $SWITCH").assertDoesNotExist()
        onNodeWithContentDescription(DELETE).assertIsDisplayed()
    }

    @Test
    fun showKeyboard_withoutLayoutsToSwitch_showsTheLayout() = runComposeUiTest {
        setKeyboard(layouts = emptyList())

        onNodeWithText("5").performClick()

        assertEquals("5", typedText)
    }

    @Test
    fun changeLayout_whileAKeyIsPressed_sendsNoCharacter() = runComposeUiTest {
        setKeyboard()
        onNodeWithText("5").performTouchInput { down(center) }

        layout = CapitalLetters
        waitForIdle()
        onRoot().performTouchInput { up() }

        assertEquals("", typedText)
    }

    @Test
    fun showSwitchKey_namesTheNextLayoutAndTheActionForScreenReaders() = runComposeUiTest {
        setKeyboard()

        onNodeWithContentDescription("ABC, $SWITCH").performClick()

        onNodeWithContentDescription("123, $SWITCH").assertIsDisplayed()
    }

    @Test
    fun clickSwitchKey_keepsTheFocusOnIt() = runComposeUiTest {
        setKeyboard()
        val switchKey = onNodeWithContentDescription("ABC, $SWITCH")
        switchKey.requestFocus()

        switchKey.performSemanticsAction(SemanticsActions.OnClick)

        onNodeWithContentDescription("123, $SWITCH").assertIsFocused()
    }

    @Test
    fun createLayout_withoutCharacters_namesTheLayoutInTheError() {
        val error = assertFailsWith<IllegalArgumentException> { KeyboardLayout(label = "XYZ", rows = listOf("")) }

        assertTrue("XYZ" in error.message.orEmpty())
    }

    @Test
    fun createLayout_withShiftRowsOfAnotherLength_namesTheLayoutInTheError() {
        val error = assertFailsWith<IllegalArgumentException> {
            KeyboardLayout(label = "XYZ", rows = listOf("xyz"), shiftRows = listOf("XY"))
        }

        assertTrue("XYZ" in error.message.orEmpty())
    }

    @Test
    fun switchLayout_keepsTheKeyboardHeight() = assertSwitchKeepsHeight(fontScale = 1f)

    @Test
    fun switchLayout_inLargeFont_keepsTheKeyboardHeight() = assertSwitchKeepsHeight(fontScale = 3f)

    @Test
    fun showLetters_givesTheLetterKeysOfAllRowsTheSameWidth() = runComposeUiTest {
        layout = CapitalLetters
        setKeyboard()

        val widths = listOf("Q", "A", "Z").map { onNodeWithText(it).getUnclippedBoundsInRoot().width.value }

        assertTrue(widths.max() - widths.min() <= WIDTH_TOLERANCE, "Key widths: $widths")
    }

    @Test
    fun showLayout_withManyKeysInARow_usesTheNarrowKeySpacing() = runComposeUiTest {
        setKeyboard(theme = SPACING_THEME)

        assertEquals(SPACING_THEME.keySpacing.value, spaceBetweenKeys("1", "2"), DP_TOLERANCE)

        layout = CapitalLetters
        waitForIdle()

        assertEquals(SPACING_THEME.narrowKeySpacing.value, spaceBetweenKeys("Q", "W"), DP_TOLERANCE)
    }

    @Test
    fun showDigits_withALowNarrowKeyColumnCount_usesTheNarrowKeySpacing() = runComposeUiTest {
        setKeyboard(theme = SPACING_THEME.copy(narrowKeyColumnCount = Digits.rows.first().length))

        assertEquals(SPACING_THEME.narrowKeySpacing.value, spaceBetweenKeys("1", "2"), DP_TOLERANCE)
    }

    @Test
    fun clickKeysInQuickSuccession_sendsEveryClick() = runComposeUiTest {
        mainClock.autoAdvance = false
        layout = CapitalLetters
        setKeyboard()

        repeat(QUICK_CLICK_COUNT) { onNodeWithText("A").performClick() }
        repeat(QUICK_CLICK_COUNT) { onNodeWithContentDescription(DELETE).performClick() }

        assertEquals("A".repeat(QUICK_CLICK_COUNT), typedText)
        assertEquals(QUICK_CLICK_COUNT, deleteClickCount)
    }

    @Test
    fun holdDeleteKey_deletesUntilTheRelease() = runComposeUiTest {
        mainClock.autoAdvance = false
        setKeyboard()
        val deleteKey = onNodeWithContentDescription(DELETE)

        deleteKey.performTouchInput { down(center) }
        mainClock.advanceTimeBy(HOLD_MILLIS)
        val countWhileHeld = deleteClickCount
        deleteKey.performTouchInput { up() }
        mainClock.advanceTimeBy(HOLD_MILLIS)

        assertTrue(countWhileHeld > 5, "Deleted while held: $countWhileHeld")
        assertEquals(countWhileHeld, deleteClickCount)
    }

    @Test
    fun clickDeleteKey_rightAfterAHold_deletesOneMore() = runComposeUiTest {
        mainClock.autoAdvance = false
        setKeyboard()
        val deleteKey = onNodeWithContentDescription(DELETE)
        deleteKey.performTouchInput { down(center) }
        mainClock.advanceTimeBy(HOLD_MILLIS)
        deleteKey.performTouchInput { up() }
        val countAfterHold = deleteClickCount

        deleteKey.performClick()

        assertEquals(countAfterHold + 1, deleteClickCount)
    }

    @Test
    fun clickDeleteKey_afterAHoldThatLeavesTheKey_deletesOneMore() = runComposeUiTest {
        mainClock.autoAdvance = false
        setKeyboard()
        val deleteKey = onNodeWithContentDescription(DELETE)
        deleteKey.performTouchInput { down(center) }
        mainClock.advanceTimeBy(HOLD_MILLIS)
        deleteKey.performTouchInput { moveTo(topLeft - Offset(x = width * 2f, y = height * 2f)) }
        mainClock.advanceTimeByFrame()
        val countAfterLeave = deleteClickCount
        mainClock.advanceTimeBy(HOLD_MILLIS)
        deleteKey.performTouchInput { up() }
        assertEquals(countAfterLeave, deleteClickCount)

        deleteKey.performClick()

        assertEquals(countAfterLeave + 1, deleteClickCount)
    }

    @Test
    fun clickDeleteKey_withAScreenReaderAfterACancelledHold_deletesOneMore() = runComposeUiTest {
        mainClock.autoAdvance = false
        setKeyboard()
        val deleteKey = onNodeWithContentDescription(DELETE)
        deleteKey.performTouchInput { down(center) }
        mainClock.advanceTimeBy(HOLD_MILLIS)
        deleteKey.performTouchInput { cancel() }
        mainClock.advanceTimeByFrame()
        val countAfterHold = deleteClickCount

        deleteKey.performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(countAfterHold + 1, deleteClickCount)
    }

    @Test
    fun holdCharacterKey_sendsItOnce() = runComposeUiTest {
        mainClock.autoAdvance = false
        setKeyboard()

        onNodeWithText("5").performTouchInput { down(center) }
        mainClock.advanceTimeBy(HOLD_MILLIS)
        onNodeWithText("5").performTouchInput { up() }

        assertEquals("5", typedText)
    }

    @Test
    fun clickKeys_whileDisabled_changesNothing() = runComposeUiTest {
        setKeyboard(isEnabled = false)

        onNodeWithText("5").assertIsNotEnabled().performClick()
        onNodeWithContentDescription("ABC, $SWITCH").assertIsNotEnabled().performClick()
        onNodeWithContentDescription(DELETE).assertIsNotEnabled().performClick()

        assertEquals("", typedText)
        assertEquals(Digits, layout)
        assertEquals(0, deleteClickCount)
    }

    @Test
    fun showLetters_inRightToLeftLayout_keepsTheKeyOrder() = runComposeUiTest {
        layout = CapitalLetters
        setKeyboard(layoutDirection = LayoutDirection.Rtl)

        val keys = listOf(
            onNodeWithContentDescription("123, $SWITCH"),
            onNodeWithText("Z"),
            onNodeWithText("M"),
            onNodeWithContentDescription(DELETE)
        )
        val lefts = keys.map { it.getUnclippedBoundsInRoot().left }

        assertEquals(lefts.sorted(), lefts)
    }

    private fun assertSwitchKeepsHeight(fontScale: Float) = runComposeUiTest {
        setKeyboard(fontScale = fontScale)
        val heightWithDigits = keyboardHeight()

        layout = CapitalLetters
        waitForIdle()

        assertEquals(heightWithDigits, keyboardHeight(), DP_TOLERANCE)
    }

    private fun ComposeUiTest.keyboardHeight() = onNodeWithTag(KEYBOARD).getUnclippedBoundsInRoot().height.value

    private fun ComposeUiTest.spaceBetweenKeys(leftKey: String, rightKey: String): Float {
        val leftBounds = onNodeWithText(leftKey).getUnclippedBoundsInRoot()
        val rightBounds = onNodeWithText(rightKey).getUnclippedBoundsInRoot()

        return (rightBounds.left - leftBounds.right).value
    }

    private fun ComposeUiTest.setKeyboard(
        layouts: List<KeyboardLayout> = listOf(Digits, CapitalLetters),
        isEnabled: Boolean = true,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        fontScale: Float = 1f,
        theme: KeyboardTheme = KeyboardTheme()
    ) = setContent {
        CompositionLocalProvider(
            LocalLayoutDirection provides layoutDirection,
            LocalDensity provides Density(density = LocalDensity.current.density, fontScale = fontScale)
        ) {
            AppTheme {
                CustomKeyboard(
                    layout = layout,
                    onLayoutChange = { layout = it },
                    onCharacterClick = { character -> typedText += character },
                    onDeleteClick = { deleteClickCount++ },
                    modifier = Modifier.testTag(KEYBOARD),
                    layouts = layouts,
                    isEnabled = isEnabled,
                    switchKeyDescription = SWITCH,
                    shiftKeyDescription = SHIFT,
                    deleteKeyDescription = DELETE,
                    theme = theme
                )
            }
        }
    }

    private companion object {
        const val KEYBOARD = "keyboard"
        const val SWITCH = "Change the keyboard"
        const val SHIFT = "Switch between small and capital letters"
        const val DELETE = "Delete the last character"
        const val QUICK_CLICK_COUNT = 4
        const val HOLD_MILLIS = 1_500L
        const val DP_TOLERANCE = 0.5f
        const val WIDTH_TOLERANCE = 1f
        val SPACING_THEME = KeyboardTheme(keySpacing = 12.dp, narrowKeySpacing = 3.dp)
    }
}
