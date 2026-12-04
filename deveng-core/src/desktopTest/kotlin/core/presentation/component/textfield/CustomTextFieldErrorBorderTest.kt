package core.presentation.component.textfield

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import core.presentation.theme.ComponentTheme
import core.presentation.theme.DefaultComponentTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CustomTextFieldErrorBorderTest {

    @Test
    fun setContent_withAnErrorAndAThemeErrorBorder_drawsTheErrorBorder() = runDesktopComposeUiTest {
        showTextField(componentTheme = createComponentThemeWithAnErrorBorder(), errorMessage = ERROR_MESSAGE)

        assertTrue(findColors().any { it.isCloseTo(ERROR_BORDER_COLOR) })
    }

    @Test
    fun focusTheField_withAnErrorAndAThemeErrorBorder_keepsTheErrorBorder() = runDesktopComposeUiTest {
        showTextField(componentTheme = createComponentThemeWithAnErrorBorder(), errorMessage = ERROR_MESSAGE)

        onNode(hasSetTextAction()).requestFocus()

        assertTrue(findColors().any { it.isCloseTo(ERROR_BORDER_COLOR) })
    }

    @Test
    fun setContent_withAnErrorAndTheNormalBorderTurnedOff_drawsTheErrorBorder() = runDesktopComposeUiTest {
        showTextField(componentTheme = createComponentThemeWithAnErrorBorder(isBorderActive = false), errorMessage = ERROR_MESSAGE)

        assertTrue(findColors().any { it.isCloseTo(ERROR_BORDER_COLOR) })
    }

    @Test
    fun setContent_withoutAnErrorAndWithAThemeErrorBorder_drawsNoErrorBorder() = runDesktopComposeUiTest {
        showTextField(componentTheme = createComponentThemeWithAnErrorBorder(), errorMessage = null)

        assertFalse(findColors().any { it.isCloseTo(ERROR_BORDER_COLOR) })
    }

    @Test
    fun setContent_withAnErrorAndNoThemeErrorBorder_drawsNoErrorBorder() = runDesktopComposeUiTest {
        showTextField(componentTheme = DefaultComponentTheme, errorMessage = ERROR_MESSAGE)

        assertFalse(findColors().any { it.isCloseTo(ERROR_BORDER_COLOR) })
    }

    private fun ComposeUiTest.showTextField(componentTheme: ComponentTheme, errorMessage: String?) {
        setContent {
            AppTheme(darkTheme = false, componentTheme = componentTheme) {
                CustomTextField(value = FIELD_VALUE, errorMessage = errorMessage, onValueChange = {})
            }
        }
    }

    private fun createComponentThemeWithAnErrorBorder(isBorderActive: Boolean = true): ComponentTheme = DefaultComponentTheme.copy(
        customTextField = DefaultComponentTheme.customTextField.copy(
            isBorderActive = isBorderActive,
            errorBorderStroke = BorderStroke(ERROR_BORDER_WIDTH, ERROR_BORDER_COLOR)
        )
    )

    private fun ComposeUiTest.findColors(): List<Color> {
        val pixelMap = onRoot().captureToImage().toPixelMap()
        return (0 until pixelMap.width).flatMap { x -> (0 until pixelMap.height).map { y -> pixelMap[x, y] } }
    }

    private fun Color.isCloseTo(expected: Color): Boolean =
        abs(red - expected.red) < COLOR_TOLERANCE &&
            abs(green - expected.green) < COLOR_TOLERANCE &&
            abs(blue - expected.blue) < COLOR_TOLERANCE

    private companion object {
        const val FIELD_VALUE = "name@"
        const val ERROR_MESSAGE = "Enter a valid email address."
        const val COLOR_TOLERANCE = 0.05f
        val ERROR_BORDER_COLOR = Color.Green
        val ERROR_BORDER_WIDTH = 3.dp
    }
}
