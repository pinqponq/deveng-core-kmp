package core.presentation.component.qrcode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import core.presentation.component.Slot
import core.presentation.theme.AppTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class QrCodePanelScreenshotTest {

    @Test
    fun readableCode_matchesBaseline() = capturePanel(name = "qr_code_panel_code", coverContent = null)

    @Test
    fun coveredCode_matchesBaseline() = capturePanel(
        name = "qr_code_panel_covered",
        coverContent = { Text(text = "This code is no longer valid", color = Color.Black) }
    )

    @Test
    fun missingCode_matchesBaseline() = capturePanel(name = "qr_code_panel_loading", data = null, coverContent = null)

    @Test
    fun codeInAWiderSpace_isNotCropped() =
        capturePanel(name = "qr_code_panel_fill_width", coverContent = null, modifier = Modifier.fillMaxWidth())

    private fun capturePanel(
        name: String,
        coverContent: Slot?,
        data: String? = "sign-in-code",
        modifier: Modifier = Modifier
    ) =
        runDesktopComposeUiTest(width = CANVAS_SIZE_PX, height = CANVAS_SIZE_PX) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                    AppTheme(darkTheme = true) {
                        Box(modifier = Modifier.background(Color.DarkGray).padding(16.dp)) {
                            QrCodePanel(data = data, modifier = modifier, coverContent = coverContent)
                        }
                    }
                }
            }

            waitForIdle()

            onRoot().captureRoboImage(filePath = screenshotPath(name = name))
        }

    private companion object {
        const val CANVAS_SIZE_PX = 800
    }
}
