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

// deveng-core's own tests cannot use core.testing.ScreenRobot, because deveng-core-testing depends on deveng-core.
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

    fun type(text: String) = apply {
        field.performTextInput(text)
    }

    fun pressBackspace() = apply {
        field.performKeyInput { pressKey(Key.Backspace) }
    }

    fun pressDone() = apply {
        field.performImeAction()
    }

    fun clickFirstBox() = apply {
        firstBox.performClick()
        composeUiTest.waitForIdle()
    }

    fun longPressFirstBox() = apply {
        firstBox.performTouchInput { longClick() }
        composeUiTest.waitForIdle()
    }

    fun paste(clipboardText: String?) = apply {
        clipboardManager.content = clipboardText?.let(::AnnotatedString)
        longPressFirstBox()
        composeUiTest.runOnUiThread { assertNotNull(textToolbar.onPaste).invoke() }
        composeUiTest.waitForIdle()
    }

    fun assertFieldText(expected: String) = apply {
        field.assert(
            SemanticsMatcher("editable text is $expected") { node ->
                node.config.getOrNull(SemanticsProperties.EditableText)?.text == expected
            }
        )
    }

    fun assertFieldFocused() = apply {
        field.assertIsFocused()
    }

    fun assertFieldNotFocused() = apply {
        field.assertIsNotFocused()
    }
}
