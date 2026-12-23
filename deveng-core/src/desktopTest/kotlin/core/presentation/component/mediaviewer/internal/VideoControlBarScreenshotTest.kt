package core.presentation.component.mediaviewer.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import core.presentation.theme.AppTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class VideoControlBarScreenshotTest {

    @Test
    fun controlBar_whilePlaying_matchesBaseline() = captureControlBar(
        name = "video_control_bar_playing",
        playbackState = VideoPlaybackState(isPlaying = true, positionSeconds = 5f, durationSeconds = 20f),
    )

    @Test
    fun controlBar_whilePausedAndMuted_matchesBaseline() = captureControlBar(
        name = "video_control_bar_paused_muted",
        playbackState = VideoPlaybackState(isMuted = true, positionSeconds = 754f, durationSeconds = 1508f),
    )

    private fun captureControlBar(name: String, playbackState: VideoPlaybackState) =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                    AppTheme(darkTheme = false) {
                        Box(modifier = Modifier.testTag(BAR_TAG).background(color = Color.Gray)) {
                            VideoControlBar(
                                uiState = VideoControlsState().controlBarUiState(playbackState = playbackState),
                                onPlayPauseButtonClick = {},
                                onMuteButtonClick = {},
                                onScrub = {},
                                onScrubFinished = {},
                            )
                        }
                    }
                }
            }
            waitForIdle()

            onNodeWithTag(BAR_TAG).captureRoboImage(filePath = screenshotPath(name = name))
        }

    private companion object {
        const val CANVAS_WIDTH_PX = 720
        const val CANVAS_HEIGHT_PX = 200
        const val BAR_TAG = "video_control_bar"
    }
}
