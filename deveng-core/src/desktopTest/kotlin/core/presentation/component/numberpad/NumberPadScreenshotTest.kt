package core.presentation.component.numberpad

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.presentation.theme.AppTheme
import core.presentation.theme.ComponentTheme
import core.presentation.theme.NumberPadTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class NumberPadScreenshotTest {

    @Test
    fun pad_matchesBaseline() = capturePad(name = "number_pad")

    @Test
    fun disabledPad_matchesBaseline() = capturePad(name = "number_pad_disabled", isEnabled = false)

    @Test
    fun padInLargeFont_matchesBaseline() = capturePad(name = "number_pad_large_font", fontScale = 2f)

    @Test
    fun padWithCustomTheme_matchesBaseline() = capturePad(name = "number_pad_custom_theme", theme = CUSTOM_THEME)

    private fun capturePad(
        name: String,
        isEnabled: Boolean = true,
        fontScale: Float = 1f,
        theme: NumberPadTheme = NumberPadTheme()
    ) = runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = SCREENSHOT_DENSITY, fontScale = fontScale)
            ) {
                AppTheme(darkTheme = true, componentTheme = ComponentTheme(numberPad = theme)) {
                    Box(modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                        NumberPad(onDigitClick = {}, onDeleteClick = {}, isEnabled = isEnabled)
                    }
                }
            }
        }

        waitForIdle()

        onRoot().captureRoboImage(filePath = screenshotPath(name = name))
    }

    private companion object {
        const val CANVAS_WIDTH_PX = 720
        const val CANVAS_HEIGHT_PX = 720
        val CUSTOM_THEME = NumberPadTheme(
            keyColor = Color(0xFFE8F0FE),
            keyContentColor = Color(0xFF1A3E8C),
            keyShape = CircleShape,
            keyHeight = 64.dp,
            keySpacing = 12.dp,
            digitTextStyle = TextStyle(fontSize = 28.sp)
        )
    }
}
