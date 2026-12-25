package core.videotrim

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import core.testing.PHONE_SCREENSHOT_DENSITY
import core.testing.PHONE_SCREENSHOT_HEIGHT_PX
import core.testing.PHONE_SCREENSHOT_WIDTH_PX
import core.testing.createScreenshotPath
import core.videotrim.fake.FakeVideoTrimPlatform
import core.videotrim.fake.FakeVideoTrimmer
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class VideoTrimScreenScreenshotTest {
    private val platform = FakeVideoTrimPlatform()

    @Test
    fun editing_inLightTheme_matchesBaseline() = capture("video_trim_editing_light", selectedEndMillis = 45_000f)

    @Test
    fun editing_inDarkTheme_matchesBaseline() =
        capture("video_trim_editing_dark", selectedEndMillis = 45_000f, isDarkTheme = true)

    @Test
    fun overTheLimit_withLargeText_matchesBaseline() =
        capture("video_trim_over_limit_large_text", selectedEndMillis = 80_000f, fontScale = 1.5f)

    @Test
    fun overTheLimit_matchesBaseline() = capture("video_trim_over_limit", selectedEndMillis = 80_000f)

    @Test
    fun overTheLimit_inDarkTheme_matchesBaseline() =
        capture("video_trim_over_limit_dark", selectedEndMillis = 80_000f, isDarkTheme = true)

    @Test
    fun trimming_matchesBaseline() {
        platform.trimmer.reportedProgress = 0.42f
        capture("video_trim_progress", clickedText = TestTexts.confirmButton)
    }

    @Test
    fun trimFailed_matchesBaseline() {
        platform.trimmer.result = VideoTrimResult.Failed(IllegalStateException("No encoder"))
        capture("video_trim_failed", clickedText = TestTexts.confirmButton)
    }

    @Test
    fun loadFailed_matchesBaseline() {
        platform.trimmer.metadata = null
        capture("video_trim_load_failed")
    }

    @Test
    fun unsupported_matchesBaseline() =
        capture("video_trim_unsupported", platform = FakeVideoTrimPlatform(FakeVideoTrimmer(isSupported = false)))

    private fun capture(
        name: String,
        platform: FakeVideoTrimPlatform = this.platform,
        selectedEndMillis: Float? = null,
        clickedText: String? = null,
        isDarkTheme: Boolean = false,
        fontScale: Float = 1f,
    ) = runDesktopComposeUiTest(width = PHONE_SCREENSHOT_WIDTH_PX, height = PHONE_SCREENSHOT_HEIGHT_PX) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(PHONE_SCREENSHOT_DENSITY, fontScale)) {
                TestVideoTrimScreen(platform, VideoTrimLimits(maxDurationMillis = 60_000), isDarkTheme)
            }
        }
        if (selectedEndMillis != null) {
            onNodeWithContentDescription(TestTexts.startHandleDescription)
                .performSemanticsAction(SemanticsActions.SetProgress) { it(15_000f) }
            onNodeWithContentDescription(TestTexts.endHandleDescription)
                .performSemanticsAction(SemanticsActions.SetProgress) { it(selectedEndMillis) }
        }
        clickedText?.let { onNodeWithText(it).performClick() }
        waitForIdle()

        onRoot().captureRoboImage(filePath = createScreenshotPath(name))
    }
}
