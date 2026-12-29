package core.presentation.component.keyboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import core.presentation.component.keyboard.KeyboardLayout.Companion.CapitalLetters
import core.presentation.component.keyboard.KeyboardLayout.Companion.Digits
import core.presentation.component.keyboard.KeyboardLayout.Companion.Letters
import core.presentation.theme.AppTheme
import core.presentation.theme.KeyboardTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CustomKeyboardScreenshotTest {

    @Test
    fun digits_matchBaseline() = captureKeyboard(name = "custom_keyboard_digits", layout = Digits)

    @Test
    fun letters_matchBaseline() = captureKeyboard(name = "custom_keyboard_letters", layout = Letters)

    @Test
    fun capitalLetters_matchBaseline() = captureKeyboard(
        name = "custom_keyboard_capital_letters",
        layout = CapitalLetters,
        layouts = listOf(Digits, CapitalLetters)
    )

    @Test
    fun lettersInLargeFont_matchBaseline() =
        captureKeyboard(name = "custom_keyboard_letters_large_font", layout = Letters, fontScale = 2f)

    @Test
    fun onlyLettersInVeryLargeFont_matchBaseline() = captureKeyboard(
        name = "custom_keyboard_letters_very_large_font",
        layout = Letters,
        layouts = listOf(Letters),
        fontScale = 3f
    )

    @Test
    fun disabledLetters_matchBaseline() =
        captureKeyboard(name = "custom_keyboard_letters_disabled", layout = Letters, isEnabled = false)

    @Test
    fun lettersRightAfterAQuickTap_matchBaseline() =
        captureKeyboard(name = "custom_keyboard_letters_pressed", layout = Letters, tappedCharacter = "g")

    @Test
    fun lettersWithOwnTheme_matchBaseline() =
        captureKeyboard(name = "custom_keyboard_custom_theme", layout = Letters, theme = CUSTOM_THEME)

    @Test
    fun lettersWithDigitRowOnWideScreen_matchBaseline() = captureKeyboard(
        name = "custom_keyboard_letters_with_digit_row",
        layout = Letters.withDigitRow(),
        layouts = listOf(Letters.withDigitRow()),
        widthPx = WIDE_CANVAS_WIDTH_PX
    )

    private fun captureKeyboard(
        name: String,
        layout: KeyboardLayout,
        layouts: List<KeyboardLayout> = listOf(Digits, Letters),
        isEnabled: Boolean = true,
        fontScale: Float = 1f,
        widthPx: Int = CANVAS_WIDTH_PX,
        tappedCharacter: String? = null,
        theme: KeyboardTheme = KeyboardTheme()
    ) = runDesktopComposeUiTest(width = widthPx, height = CANVAS_HEIGHT_PX) {
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = SCREENSHOT_DENSITY, fontScale = fontScale)
            ) {
                AppTheme(darkTheme = true) {
                    Box(modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                        CustomKeyboard(
                            layout = layout,
                            onLayoutChange = {},
                            onCharacterClick = {},
                            onDeleteClick = {},
                            layouts = layouts,
                            isEnabled = isEnabled,
                            theme = theme
                        )
                    }
                }
            }
        }

        waitForIdle()

        if (tappedCharacter != null) {
            mainClock.autoAdvance = false
            onNodeWithText(tappedCharacter).performClick()
            mainClock.advanceTimeByFrame()
        }

        onRoot().captureRoboImage(filePath = screenshotPath(name = name))
    }

    private companion object {
        const val CANVAS_WIDTH_PX = 854
        const val WIDE_CANVAS_WIDTH_PX = 1600
        const val CANVAS_HEIGHT_PX = 720
        val CUSTOM_THEME = KeyboardTheme(
            keyColor = Color.White,
            keyContentColor = Color(0xFF1A3E8C),
            keyShape = RoundedCornerShape(6.dp),
            actionKeyColor = Color(0xFF1A3E8C),
            actionKeyContentColor = Color.White,
            keyBorder = BorderStroke(width = 1.dp, color = Color(0xFF1A3E8C))
        )
    }
}
