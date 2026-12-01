@file:Suppress("DEPRECATION")

package core.presentation.component.otpview

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import core.presentation.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OtpViewTest {

    private val textToolbar = FakeTextToolbar()
    private val clipboardManager = FakeClipboardManager()
    private val changedCodes = mutableListOf<String>()
    private var code by mutableStateOf("")
    private var isShown by mutableStateOf(true)

    @Test
    fun longPressOnABox_offersToPasteNextToTheBoxes() = runDesktopComposeUiTest {
        showOtpView()

        longPressFirstBox()

        assertNotNull(textToolbar.onPaste)
        assertTrue(textToolbar.menuRect.width > 0f)
    }

    @Test
    fun paste_withTheWholeCode_fillsTheBoxes() = runDesktopComposeUiTest {
        showOtpView()

        paste("123456")

        assertEquals(listOf("123456"), changedCodes)
        onNodeWithText("6").assertExists()
        assertNull(textToolbar.onPaste)
    }

    @Test
    fun paste_withWhiteSpaceAroundTheCode_removesIt() = runDesktopComposeUiTest {
        showOtpView()

        paste(" 123456\n")

        assertEquals(listOf("123456"), changedCodes)
    }

    @Test
    fun paste_withALetter_changesNothing() = runDesktopComposeUiTest {
        showOtpView()

        paste("12a456")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun paste_longerThanTheCode_changesNothing() = runDesktopComposeUiTest {
        showOtpView()

        paste("1234567")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun paste_withAnEmptyClipboard_keepsTheTypedDigits() = runDesktopComposeUiTest {
        code = "12"
        showOtpView()

        paste(null)

        assertEquals(emptyList(), changedCodes)
        assertEquals("12", code)
    }

    @Test
    fun paste_whenLettersAreAllowed_uppercasesThem() = runDesktopComposeUiTest {
        showOtpView(allowLetters = true)

        paste("ab12cd")

        assertEquals(listOf("AB12CD"), changedCodes)
    }

    @Test
    fun typingAfterPastingAPartOfTheCode_continuesFromThePastedText() = runDesktopComposeUiTest {
        showOtpView()
        onNode(hasSetTextAction()).performTextInput("9")

        paste("123")
        onBoxes()[0].performClick()
        onNode(hasSetTextAction()).performTextInput("4")

        assertEquals(listOf("9", "123", "1234"), changedCodes)
    }

    @Test
    fun typing_aLetterWhenOnlyDigitsAreAllowed_changesNothing() = runDesktopComposeUiTest {
        showOtpView()

        onNode(hasSetTextAction()).performTextInput("a")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun typing_whileTheMenuIsOpen_closesIt() = runDesktopComposeUiTest {
        showOtpView()
        longPressFirstBox()

        onNode(hasSetTextAction()).performTextInput("1")
        waitForIdle()

        assertNull(textToolbar.onPaste)
    }

    @Test
    fun clickOnABox_whileTheMenuIsOpen_closesIt() = runDesktopComposeUiTest {
        showOtpView()
        longPressFirstBox()

        onBoxes()[0].performClick()
        waitForIdle()

        assertNull(textToolbar.onPaste)
    }

    @Test
    fun leavingTheScreen_closesTheMenu() = runDesktopComposeUiTest {
        showOtpView()
        longPressFirstBox()

        isShown = false
        waitForIdle()

        assertNull(textToolbar.onPaste)
    }

    @Test
    fun typing_afterARejectedCharacter_keepsTypingAndDeleting() = runDesktopComposeUiTest {
        showOtpView()

        onNode(hasSetTextAction()).performTextInput("1")
        onNode(hasSetTextAction()).performTextInput("a")
        onNode(hasSetTextAction()).performTextInput("2")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Backspace) }

        assertEquals(listOf("1", "12", "1"), changedCodes)
    }

    @Test
    fun shortcutPaste_ofAWholeCodeAfterTypedDigits_replacesThem() = runDesktopComposeUiTest {
        showOtpView()
        onNode(hasSetTextAction()).performTextInput("99")

        onNode(hasSetTextAction()).performTextInput(" 123456")

        assertEquals(listOf("99", "123456"), changedCodes)
    }

    @Test
    fun shortcutPaste_overAFullCode_replacesIt() = runDesktopComposeUiTest {
        code = "111111"
        showOtpView()
        onBoxes()[0].performClick()

        onNode(hasSetTextAction()).performTextInput("222222")

        assertEquals(listOf("222222"), changedCodes)
    }

    @Test
    fun paste_whenLettersAreAllowed_rejectsSymbols() = runDesktopComposeUiTest {
        showOtpView(allowLetters = true)

        paste("AB-12C")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun paste_ofAPartOfTheCode_isTheTextOfTheFocusedField() = runDesktopComposeUiTest {
        showOtpView()
        onNode(hasSetTextAction()).performTextInput("9")

        paste("123")

        onNode(hasSetTextAction()).assert(hasEditableText("123"))
    }

    @Test
    fun keyboardDone_callsOnDone() = runDesktopComposeUiTest {
        var doneCount = 0
        showOtpView(onDone = { doneCount++ })

        onNode(hasSetTextAction()).performImeAction()

        assertEquals(1, doneCount)
    }

    @Test
    fun keyboardDone_leavesTheField() = runDesktopComposeUiTest {
        showOtpView()
        onBoxes()[0].performClick()
        onNode(hasSetTextAction()).assertIsFocused()

        onNode(hasSetTextAction()).performImeAction()

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun changeByTheCaller_whileTheFieldIsFocused_isTypedOnFrom() = runDesktopComposeUiTest {
        showOtpView()
        onNode(hasSetTextAction()).performTextInput("1")

        code = "987"
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput("6")

        assertEquals(listOf("1", "9876"), changedCodes)
    }

    @Test
    fun otpDigit_showsItsValueAndCallsOnDigitClick() = runDesktopComposeUiTest {
        var clickCount = 0
        setContent {
            AppTheme(darkTheme = false) {
                OtpDigit(modifier = Modifier, value = "7", isError = false, isFocused = false, onDigitClick = { clickCount++ })
            }
        }

        onNodeWithText("7").performClick()

        assertEquals(1, clickCount)
    }

    private fun hasEditableText(expected: String) = SemanticsMatcher("editable text is $expected") { node ->
        node.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
    }

    private fun ComposeUiTest.showOtpView(allowLetters: Boolean = false, onDone: (() -> Unit)? = null) {
        setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalTextToolbar provides textToolbar,
                    LocalClipboardManager provides clipboardManager
                ) {
                    if (isShown) {
                        OtpView(
                            otpDigits = code,
                            onDigitChanged = { changedCode ->
                                changedCodes += changedCode
                                code = changedCode
                            },
                            allowLetters = allowLetters,
                            onDone = onDone
                        )
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.onBoxes() = onAllNodes(
        hasClickAction() and SemanticsMatcher("takes no text") { node -> !hasSetTextAction().matches(node) }
    )

    private fun ComposeUiTest.longPressFirstBox() {
        onBoxes()[0].performTouchInput { longClick() }
        waitForIdle()
    }

    private fun ComposeUiTest.paste(clipboardText: String?) {
        clipboardManager.content = clipboardText?.let(::AnnotatedString)
        longPressFirstBox()
        runOnUiThread { assertNotNull(textToolbar.onPaste).invoke() }
        waitForIdle()
    }
}

private class FakeClipboardManager : ClipboardManager {
    var content: AnnotatedString? = null

    override fun getText(): AnnotatedString? = content

    override fun setText(annotatedString: AnnotatedString) {
        content = annotatedString
    }
}

private class FakeTextToolbar : TextToolbar {
    var onPaste: (() -> Unit)? = null
    var menuRect: Rect = Rect.Zero

    override val status: TextToolbarStatus
        get() = if (onPaste == null) TextToolbarStatus.Hidden else TextToolbarStatus.Shown

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        menuRect = rect
        onPaste = onPasteRequested
    }

    override fun hide() {
        onPaste = null
    }
}
