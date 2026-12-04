@file:Suppress("DEPRECATION")

package core.presentation.component.otpview

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import core.presentation.component.otpview.fake.FakeClipboardManager
import core.presentation.component.otpview.fake.FakeSoftwareKeyboardController
import core.presentation.component.otpview.fake.FakeTextToolbar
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
    private val keyboardController = FakeSoftwareKeyboardController()
    private val changedCodes = mutableListOf<String>()
    private var code by mutableStateOf("")
    private var isShown by mutableStateOf(true)

    @Test
    fun longPress_onABox_offersPasteNextToTheBoxes() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.longPressFirstBox()

        assertNotNull(textToolbar.onPaste)
        assertTrue(textToolbar.menuRect.width > 0f)
    }

    @Test
    fun paste_withTheWholeCode_fillsTheBoxes() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.paste(FULL_CODE)

        assertEquals(listOf(FULL_CODE), changedCodes)
        onNodeWithText("6").assertExists()
        assertNull(textToolbar.onPaste)
    }

    @Test
    fun paste_withWhiteSpaceAroundTheCode_removesIt() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.paste(" $FULL_CODE\n")

        assertEquals(listOf(FULL_CODE), changedCodes)
    }

    @Test
    fun paste_withALetter_changesNothing() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.paste("12a456")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun paste_longerThanTheCode_changesNothing() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.paste("1234567")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun paste_withAnEmptyClipboard_keepsTheTypedDigits() = runDesktopComposeUiTest {
        code = FIRST_TWO_DIGITS
        val robot = showOtpView()

        robot.paste(null)

        assertEquals(emptyList(), changedCodes)
        assertEquals(FIRST_TWO_DIGITS, code)
    }

    @Test
    fun paste_whenLettersAreAllowed_uppercasesThem() = runDesktopComposeUiTest {
        val robot = showOtpView(allowLetters = true)

        robot.paste("ab12cd")

        assertEquals(listOf("AB12CD"), changedCodes)
    }

    @Test
    fun paste_whenLettersAreAllowed_rejectsSymbols() = runDesktopComposeUiTest {
        val robot = showOtpView(allowLetters = true)

        robot.paste("AB-12C")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun paste_ofAPartOfTheCode_becomesTheTextOfTheField() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.type(TYPED_DIGIT)

        robot.paste(PARTIAL_CODE)

        robot.assertFieldText(PARTIAL_CODE)
    }

    @Test
    fun typing_afterPastingAPartOfTheCode_continuesFromThePastedText() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.type(TYPED_DIGIT)
        robot.paste(PARTIAL_CODE)
        robot.clickFirstBox()

        robot.type(NEXT_DIGIT)

        assertEquals(listOf(TYPED_DIGIT, PARTIAL_CODE, PARTIAL_CODE + NEXT_DIGIT), changedCodes)
    }

    @Test
    fun typing_aLetterWhenOnlyDigitsAreAllowed_changesNothing() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.type("a")

        assertEquals(emptyList(), changedCodes)
    }

    @Test
    fun typing_whileTheMenuIsOpen_closesIt() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.longPressFirstBox()

        robot.type(FIRST_DIGIT)
        waitForIdle()

        assertNull(textToolbar.onPaste)
    }

    @Test
    fun typing_afterARejectedCharacter_keepsTypingAndDeleting() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.type(FIRST_DIGIT)
        robot.type("a")
        robot.type(SECOND_DIGIT)
        robot.pressBackspace()

        assertEquals(listOf(FIRST_DIGIT, FIRST_TWO_DIGITS, FIRST_DIGIT), changedCodes)
    }

    @Test
    fun click_onABoxWhileTheMenuIsOpen_closesIt() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.longPressFirstBox()

        robot.clickFirstBox()

        assertNull(textToolbar.onPaste)
    }

    @Test
    fun leaving_theScreenWhileTheMenuIsOpen_closesIt() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.longPressFirstBox()

        isShown = false
        waitForIdle()

        assertNull(textToolbar.onPaste)
    }

    @Test
    fun shortcutPaste_ofAWholeCodeAfterTypedDigits_replacesThem() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.type(TYPED_DIGIT + TYPED_DIGIT)

        robot.type(" $FULL_CODE")

        assertEquals(listOf(TYPED_DIGIT + TYPED_DIGIT, FULL_CODE), changedCodes)
    }

    @Test
    fun shortcutPaste_overAFullCode_replacesIt() = runDesktopComposeUiTest {
        code = "111111"
        val robot = showOtpView()
        robot.clickFirstBox()

        robot.type("222222")

        assertEquals(listOf("222222"), changedCodes)
    }

    @Test
    fun keyboardDone_onTheField_callsOnDone() = runDesktopComposeUiTest {
        var doneCount = 0
        val robot = showOtpView(onDone = { doneCount++ })

        robot.pressDone()

        assertEquals(1, doneCount)
    }

    @Test
    fun keyboardDone_onTheFocusedField_leavesTheField() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.clickFirstBox()
        robot.assertFieldFocused()

        robot.pressDone()

        robot.assertFieldNotFocused()
    }

    @Test
    fun typing_theWholeCode_keepsTheFieldFocused() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.clickFirstBox()

        robot.type(FULL_CODE)

        robot.assertFieldFocused()
    }

    @Test
    fun typing_theWholeCode_hidesTheKeyboard() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.type(FULL_CODE)
        waitForIdle()

        assertEquals(1, keyboardController.hideCount)
    }

    @Test
    fun typing_aPartOfTheCode_keepsTheKeyboard() = runDesktopComposeUiTest {
        val robot = showOtpView()

        robot.type(PARTIAL_CODE)
        waitForIdle()

        assertEquals(0, keyboardController.hideCount)
    }

    @Test
    fun callerChange_whileTheFieldIsFocused_isTypedOnFrom() = runDesktopComposeUiTest {
        val robot = showOtpView()
        robot.type(FIRST_DIGIT)

        code = CALLER_CODE
        waitForIdle()
        robot.type(LAST_DIGIT)

        assertEquals(listOf(FIRST_DIGIT, CALLER_CODE + LAST_DIGIT), changedCodes)
    }

    private fun ComposeUiTest.showOtpView(allowLetters: Boolean = false, onDone: (() -> Unit)? = null): OtpViewRobot {
        setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalTextToolbar provides textToolbar,
                    LocalClipboardManager provides clipboardManager,
                    LocalSoftwareKeyboardController provides keyboardController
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
        return OtpViewRobot(composeUiTest = this, textToolbar = textToolbar, clipboardManager = clipboardManager)
    }

    private companion object {
        const val FULL_CODE = "123456"
        const val PARTIAL_CODE = "123"
        const val TYPED_DIGIT = "9"
        const val NEXT_DIGIT = "4"
        const val FIRST_DIGIT = "1"
        const val SECOND_DIGIT = "2"
        const val FIRST_TWO_DIGITS = "12"
        const val CALLER_CODE = "987"
        const val LAST_DIGIT = "6"
    }
}
