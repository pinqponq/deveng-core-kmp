package core.presentation.component.otpview

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import core.presentation.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OtpDigitTest {

    private var clickCount = 0

    @Test
    fun otpDigit_withAValue_showsIt() = runDesktopComposeUiTest {
        showOtpDigit()

        onNodeWithText(VALUE).assertExists()
    }

    @Test
    fun click_onOtpDigit_callsOnDigitClick() = runDesktopComposeUiTest {
        showOtpDigit()

        onNodeWithText(VALUE).performClick()

        assertEquals(1, clickCount)
    }

    private fun ComposeUiTest.showOtpDigit() {
        setContent {
            AppTheme(darkTheme = false) {
                OtpDigit(modifier = Modifier, value = VALUE, isError = false, isFocused = false, onDigitClick = { clickCount++ })
            }
        }
    }

    private companion object {
        const val VALUE = "7"
    }
}
