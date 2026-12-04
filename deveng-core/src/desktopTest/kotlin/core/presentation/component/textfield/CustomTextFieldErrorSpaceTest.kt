package core.presentation.component.textfield

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import core.presentation.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CustomTextFieldErrorSpaceTest {

    @Test
    fun showError_withTheErrorSpaceReserved_keepsTheContentBelowInPlace() = runDesktopComposeUiTest {
        val record = setFieldAboveText(isErrorSpaceReserved = true)
        val belowTopWithoutError = findBelowTop()

        record.errorMessage = ERROR_MESSAGE
        waitForIdle()
        onNodeWithText(ERROR_MESSAGE).assertExists()
        assertEquals(belowTopWithoutError, findBelowTop())
    }

    @Test
    fun hideError_withTheErrorSpaceReserved_keepsTheContentBelowInPlace() = runDesktopComposeUiTest {
        val record = setFieldAboveText(isErrorSpaceReserved = true)
        val belowTopWithoutError = findBelowTop()
        record.errorMessage = ERROR_MESSAGE
        waitForIdle()

        record.errorMessage = null
        waitForIdle()

        assertEquals(belowTopWithoutError, findBelowTop())
    }

    @Test
    fun showError_withoutTheErrorSpaceReserved_movesTheContentBelowDown() = runDesktopComposeUiTest {
        val record = setFieldAboveText(isErrorSpaceReserved = false)
        val belowTopWithoutError = findBelowTop()

        record.errorMessage = ERROR_MESSAGE
        waitForIdle()

        assertTrue(findBelowTop() > belowTopWithoutError, "The text below stayed at $belowTopWithoutError")
    }

    private class FieldRecord {
        var errorMessage: String? by mutableStateOf(null)
    }

    private fun DesktopComposeUiTest.setFieldAboveText(isErrorSpaceReserved: Boolean): FieldRecord {
        val record = FieldRecord()
        setContent {
            AppTheme(darkTheme = false) {
                Column {
                    CustomTextField(
                        value = VALUE,
                        errorMessage = record.errorMessage,
                        isErrorSpaceReserved = isErrorSpaceReserved,
                        onValueChange = {}
                    )
                    Text(text = BELOW_TEXT)
                }
            }
        }
        return record
    }

    private fun DesktopComposeUiTest.findBelowTop(): Dp = onNodeWithText(BELOW_TEXT).getUnclippedBoundsInRoot().top

    private companion object {
        const val VALUE = "sef@"
        const val ERROR_MESSAGE = "Enter a valid email address."
        const val BELOW_TEXT = "Below the field"
    }
}
