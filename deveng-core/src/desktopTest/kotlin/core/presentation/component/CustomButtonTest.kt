package core.presentation.component

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import core.presentation.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CustomButtonTest {

    @Test
    fun clickButton_whenNotLoading_sendsTheClick() = runDesktopComposeUiTest {
        var clickCount = 0
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(text = BUTTON_TEXT, onClick = { clickCount++ })
            }
        }

        onNodeWithText(BUTTON_TEXT).performClick()

        assertEquals(1, clickCount)
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
    }

    @Test
    fun setContent_whileLoading_showsTheProgressInsteadOfTheText() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(text = BUTTON_TEXT, isLoading = true, onClick = {})
            }
        }

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
        onNodeWithText(BUTTON_TEXT).assertDoesNotExist()
    }

    @Test
    fun clickButton_whileLoading_sendsNothing() = runDesktopComposeUiTest {
        var clickCount = 0
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(text = BUTTON_TEXT, isLoading = true, onClick = { clickCount++ })
            }
        }

        onNode(hasClickAction()).performClick()

        assertEquals(0, clickCount)
    }

    private companion object {
        const val BUTTON_TEXT = "Send code"
    }
}
