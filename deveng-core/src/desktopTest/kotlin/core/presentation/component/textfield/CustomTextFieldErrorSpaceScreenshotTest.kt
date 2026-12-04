package core.presentation.component.textfield

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CustomTextFieldErrorSpaceScreenshotTest {

    @Test
    fun customTextField_withTheErrorSpaceReservedAndNoError_matchesBaseline() =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            captureField(name = "custom_text_field_error_space_reserved") {
                CustomTextField(value = VALUE, isErrorSpaceReserved = true, onValueChange = {})
            }
        }

    @Test
    fun customTextField_withTheErrorSpaceReservedAndAnError_matchesBaseline() =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            captureField(name = "custom_text_field_error_space_reserved_error") {
                CustomTextField(value = VALUE, errorMessage = ERROR_MESSAGE, isErrorSpaceReserved = true, onValueChange = {})
            }
        }

    private fun ComposeUiTest.captureField(name: String, field: @Composable () -> Unit) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                AppTheme(darkTheme = false) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        field()
                        Text(text = BELOW_TEXT)
                    }
                }
            }
        }

        onRoot().captureRoboImage(filePath = screenshotPath(name = name))
    }

    private companion object {
        const val CANVAS_WIDTH_PX = 720
        const val CANVAS_HEIGHT_PX = 320
        const val VALUE = "sef@"
        const val ERROR_MESSAGE = "Enter a valid email address."
        const val BELOW_TEXT = "Below the field"
    }
}
