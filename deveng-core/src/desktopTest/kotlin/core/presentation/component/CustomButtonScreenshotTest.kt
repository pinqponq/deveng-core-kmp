package core.presentation.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import core.presentation.theme.ButtonTheme
import core.presentation.theme.ComponentTheme
import core.presentation.theme.DefaultComponentTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CustomButtonScreenshotTest {

    @Test
    fun customButton_notLoading_matchesBaseline() = runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
        captureButton(name = "custom_button") {
            CustomButton(modifier = buttonModifier, text = BUTTON_TEXT, onClick = {})
        }
    }

    @Test
    fun customButton_whileLoading_matchesBaseline() = runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
        captureButton(name = "custom_button_loading") {
            CustomButton(modifier = buttonModifier, text = BUTTON_TEXT, isLoading = true, onClick = {})
        }
    }

    @Test
    fun customButton_whileLoadingAndDisabled_matchesBaseline() = runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
        captureButton(name = "custom_button_loading_disabled") {
            CustomButton(modifier = buttonModifier, text = BUTTON_TEXT, enabled = false, isLoading = true, onClick = {})
        }
    }

    @Test
    fun customButton_whileLoadingWithAThemedIndicator_matchesBaseline() = runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
        val buttonTheme = ButtonTheme(
            loadingIndicatorTrackColor = Color.Transparent,
            loadingIndicatorStrokeWidth = THEMED_STROKE_WIDTH,
            isTextCenteredWhileLoading = true
        )
        captureButton(name = "custom_button_loading_themed", componentTheme = DefaultComponentTheme.copy(button = buttonTheme)) {
            CustomButton(modifier = buttonModifier, text = BUTTON_TEXT, isLoading = true, onClick = {})
        }
    }

    private fun ComposeUiTest.captureButton(
        name: String,
        componentTheme: ComponentTheme = DefaultComponentTheme,
        button: @Composable () -> Unit
    ) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                AppTheme(darkTheme = false, componentTheme = componentTheme) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        button()
                    }
                }
            }
        }
        mainClock.advanceTimeBy(PROGRESS_ANIMATION_MILLIS)

        onRoot().captureRoboImage(filePath = screenshotPath(name = name))
    }

    private companion object {
        const val CANVAS_WIDTH_PX = 720
        const val CANVAS_HEIGHT_PX = 240
        const val PROGRESS_ANIMATION_MILLIS = 400L
        const val BUTTON_TEXT = "Send code"
        val THEMED_STROKE_WIDTH = 3.dp
        val buttonModifier = Modifier.fillMaxWidth().height(52.dp)
    }
}
