package core.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.presentation.theme.AppTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class LabeledSwitchScreenshotTest {

    @Test
    fun labeledSwitch_withLabelAtStart_matchesBaseline() =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            captureSwitches(name = "labeled_switch_label_at_start", isLabelAtStart = true)
        }

    @Test
    fun labeledSwitch_withLabelAtEnd_matchesBaseline() =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            captureSwitches(name = "labeled_switch_label_at_end", isLabelAtStart = false)
        }

    private fun ComposeUiTest.captureSwitches(name: String, isLabelAtStart: Boolean) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                AppTheme(darkTheme = false) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        listOf(SHORT_LABEL, LONG_LABEL).forEach { label ->
                            LabeledSwitch(
                                label = label,
                                isChecked = true,
                                isLabelAtStart = isLabelAtStart,
                                labelTextStyle = LABEL_TEXT_STYLE,
                                checkedTrackColor = CHECKED_TRACK_COLOR,
                                checkedBorderColor = CHECKED_TRACK_COLOR,
                                onSwitchClick = {}
                            )
                        }
                    }
                }
            }
        }

        onRoot().captureRoboImage(filePath = screenshotPath(name = name))
    }

    private companion object {
        const val CANVAS_WIDTH_PX = 624
        const val CANVAS_HEIGHT_PX = 400
        const val SHORT_LABEL = "Recording"
        const val LONG_LABEL = "Open the camera in widget mode every time the application starts"
        val CHECKED_TRACK_COLOR = Color(0xFF1B7F4B)
        val LABEL_TEXT_STYLE = TextStyle(fontSize = 16.sp, color = Color.Black)
    }
}
