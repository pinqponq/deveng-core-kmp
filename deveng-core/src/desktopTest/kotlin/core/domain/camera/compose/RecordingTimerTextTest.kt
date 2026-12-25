package core.domain.camera.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.presentation.theme.AppTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RecordingTimerTextTest {

    @Test
    fun render_onAnyPicture_drawsWhiteTextWithOverlayShadowInGivenSize() = runDesktopComposeUiTest {
        setContent { AppTheme { RecordingTimerText(TIMER_TEXT, PHOTO_MODE_FONT_SIZE) } }

        val textStyle = textStyleOf(TIMER_TEXT)

        assertEquals(cameraOverlayTextShadow(density = density), textStyle.shadow)
        assertEquals(Color.White, textStyle.color)
        assertEquals(PHOTO_MODE_FONT_SIZE, textStyle.fontSize)
    }

    @Test
    fun render_onLightPicture_isReadable() =
        captureTimerOnPicture(pictureColors = LIGHT_PICTURE_COLORS, screenshotName = "camera_recording_timer_light")

    @Test
    fun render_onDarkPicture_isReadable() =
        captureTimerOnPicture(pictureColors = DARK_PICTURE_COLORS, screenshotName = "camera_recording_timer_dark")

    private fun captureTimerOnPicture(pictureColors: List<Color>, screenshotName: String) = runDesktopComposeUiTest(
        width = SCREENSHOT_WIDTH_PX,
        height = SCREENSHOT_HEIGHT_PX,
    ) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                AppTheme {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(pictureColors)),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        RecordingTimerText(TIMER_TEXT, VIDEO_MODE_FONT_SIZE)
                        RecordingTimerText(TIMER_TEXT, PHOTO_MODE_FONT_SIZE)
                    }
                }
            }
        }
        onRoot().captureRoboImage(filePath = screenshotPath(name = screenshotName))
    }

    private fun ComposeUiTest.textStyleOf(text: String): TextStyle {
        val textLayoutResults = mutableListOf<TextLayoutResult>()
        onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(textLayoutResults) }
        return textLayoutResults.single().layoutInput.style
    }

    private companion object {
        const val TIMER_TEXT = "0:02 / 0:35"
        const val SCREENSHOT_WIDTH_PX = 320
        const val SCREENSHOT_HEIGHT_PX = 160
        val VIDEO_MODE_FONT_SIZE = 13.sp
        val PHOTO_MODE_FONT_SIZE = 16.sp
        val LIGHT_PICTURE_COLORS = listOf(Color(0xFFF4F7FA), Color(0xFFD9E2EA))
        val DARK_PICTURE_COLORS = listOf(Color(0xFF2B3038), Color(0xFF14171C))
    }
}
