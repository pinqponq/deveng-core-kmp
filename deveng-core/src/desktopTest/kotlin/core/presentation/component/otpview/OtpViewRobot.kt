package core.presentation.component.otpview

import androidx.compose.ui.input.key.Key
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.AnnotatedString
import core.presentation.component.otpview.fake.FakeClipboardManager
import core.presentation.component.otpview.fake.FakeTextToolbar
import kotlin.test.assertNotNull

// deveng-core has no shared ScreenRobot base class; this follows ServerDrivenScreenRobot.
@OptIn(ExperimentalTestApi::class)
class OtpViewRobot(
    private val composeUiTest: ComposeUiTest,
    private val textToolbar: FakeTextToolbar,
    private val clipboardManager: FakeClipboardManager
) {

    private val field get() = composeUiTest.onNode(hasSetTextAction())

    private val firstBox
        get() = composeUiTest.onAllNodes(
            hasClickAction() and SemanticsMatcher("takes no text") { node -> !hasSetTextAction().matches(node) }
        )[0]

    fun type(text: String) {
        field.performTextInput(text)
    }

    fun pressBackspace() {
        field.performKeyInput { pressKey(Key.Backspace) }
    }

    fun pressDone() {
        field.performImeAction()
    }

    fun clickFirstBox() {
        firstBox.performClick()
        composeUiTest.waitForIdle()
    }

    fun longPressFirstBox() {
        firstBox.performTouchInput { longClick() }
        composeUiTest.waitForIdle()
    }

    fun paste(clipboardText: String?) {
        clipboardManager.content = clipboardText?.let(::AnnotatedString)
        longPressFirstBox()
        composeUiTest.runOnUiThread { assertNotNull(textToolbar.onPaste).invoke() }
        composeUiTest.waitForIdle()
    }

    fun assertFieldText(expected: String) {
        field.assert(
            SemanticsMatcher("editable text is $expected") { node ->
                node.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
            }
        )
    }

    fun assertFieldFocused() {
        field.assertIsFocused()
    }

    fun assertFieldNotFocused() {
        field.assertIsNotFocused()
    }
}
