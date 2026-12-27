package core.domain.camera.scanner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DefaultScannerOverlayScreenshotTest {

    @Test
    fun corners_matchBaseline() = runDesktopComposeUiTest(width = CANVAS_SIZE_PX, height = CANVAS_SIZE_PX) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Gray)) {
                    DefaultScannerOverlay()
                }
            }
        }

        waitForIdle()

        onRoot().captureRoboImage(filePath = screenshotPath(name = "default_scanner_overlay"))
    }

    private companion object {
        const val CANVAS_SIZE_PX = 600
    }
}
