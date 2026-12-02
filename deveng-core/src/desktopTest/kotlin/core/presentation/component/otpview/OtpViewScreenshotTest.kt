package core.presentation.component.otpview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import core.presentation.theme.DefaultComponentTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class OtpViewScreenshotTest {

    @Test
    fun otpView_withAContainerColor_matchesBaseline() = runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
        val componentTheme = DefaultComponentTheme.copy(
            otpView = DefaultComponentTheme.otpView.copy(containerColor = CONTAINER_COLOR)
        )
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                AppTheme(darkTheme = false, componentTheme = componentTheme) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        OtpView(
                            otpDigits = PARTIAL_CODE,
                            onDigitChanged = {},
                            requestFocusOnFirstDisplay = false
                        )
                    }
                }
            }
        }
        waitForIdle()

        onRoot().captureRoboImage(filePath = screenshotPath(name = "otp_view_container_color"))
    }

    private companion object {
        const val CANVAS_WIDTH_PX = 720
        const val CANVAS_HEIGHT_PX = 240
        const val PARTIAL_CODE = "123"
        val CONTAINER_COLOR = Color(0xFFE3F2FD)
    }
}
