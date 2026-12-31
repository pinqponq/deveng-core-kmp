package core.videotrim

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import core.videotrim.VideoTrimScreenRobot.Companion.DRAG_MILLIS
import core.videotrim.VideoTrimScreenRobot.Companion.DRAG_PIXELS
import core.videotrim.VideoTrimScreenRobot.Companion.SCREEN_HEIGHT
import core.videotrim.VideoTrimScreenRobot.Companion.SCREEN_WIDTH
import core.videotrim.VideoTrimScreenRobot.Companion.TIME_TOLERANCE
import core.videotrim.VideoTrimScreenRobot.Companion.VIDEO_MILLIS
import core.videotrim.fake.FakeVideoTrimPlatform
import core.videotrim.fake.testVideoMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred

@OptIn(ExperimentalTestApi::class)
class VideoTrimScreenTest {
    private val platform = FakeVideoTrimPlatform()

    @Test
    fun openScreen_showsTheSelectionAndItsSize() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }
            .assertTextShown("Trim video")
            .assertTextShown("Selected 1:40.0")
            .assertTextShown("About 101.6 MB")
            .assertButtonEnabled("Use this part")
            .assertTextShown("0:00.0")
            .assertTextShown("1:40.0")
    }

    @Test
    fun dragStartHandle_movesOnlyTheStart() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }
            .dragStartHandle(DRAG_PIXELS)
            .assertStartTimeNear(DRAG_MILLIS)
            .assertEndTimeNear(VIDEO_MILLIS)

        assertEquals(robot.startTimeMillis().toLong(), platform.player.seekTimesMillis.last())
    }

    @Test
    fun dragEndHandle_movesOnlyTheEnd() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }
            .dragEndHandle(-DRAG_PIXELS)
            .assertStartTimeNear(0f)
            .assertEndTimeNear(VIDEO_MILLIS - DRAG_MILLIS)
    }

    @Test
    fun dragHandle_duringPlayback_playsAgainAfterTheFingerIsLifted() = runScreenTest { robot ->
        robot.stopClock()
            .setContent { TestVideoTrimScreen(platform) }
            .advanceFrames()
            .clickIcon("Play selection")
            .advanceFrames()
        assertTrue(platform.player.isPlaying)

        robot.holdStartHandleAfterDrag(DRAG_PIXELS).advanceFrames()
        assertFalse(platform.player.isPlaying)

        robot.releaseStartHandle().advanceFrames()
        assertTrue(platform.player.isPlaying)
    }

    @Test
    fun tapHandle_doesNotMoveIt() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }
            .tapStartHandle()
            .assertStartTime(0f)
    }

    @Test
    fun tapSelection_playsFromThere() = runScreenTest { robot ->
        robot.stopClock()
            .setContent { TestVideoTrimScreen(platform) }
            .advanceFrames()
            .tapTimelineMiddle()
            .advanceFrames()
        assertTrue(platform.player.isPlaying)
        assertEquals(VIDEO_MILLIS / 2, platform.player.seekTimesMillis.last().toFloat(), absoluteTolerance = TIME_TOLERANCE)

        robot.clickIcon("Pause").advanceFrames()
        assertFalse(platform.player.isPlaying)
    }

    @Test
    fun pinchTimeline_zoomsInAndLoadsOnlyVisibleThumbnails() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }.waitForIdle()
        val timesOfWholeVideo = platform.thumbnailLoader.loadedTimesMillis.toList()
        assertEquals(List(8) { it * 12_500L }, timesOfWholeVideo)

        robot.zoomIntoMiddle().assertHandlesHidden()

        val timesAfterZoom = platform.thumbnailLoader.loadedTimesMillis - timesOfWholeVideo.toSet()
        assertTrue(timesAfterZoom.isNotEmpty())
        assertTrue(timesAfterZoom.all { it in 20_000..80_000 }, "Loaded $timesAfterZoom")
    }

    @Test
    fun dragZoomedTimeline_movesItToTheStart() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }
            .waitForIdle()
            .zoomIntoMiddle()
            .dragTimelineToTheStart()
            .assertStartHandleShown()
            .assertStartTime(0f)

        assertFalse(platform.player.isPlaying)
    }

    @Test
    fun theme_colorsEveryPartOfTheScreen() = runScreenTest { robot ->
        platform.trimmer.result = VideoTrimResult.Failed(IllegalStateException("No encoder"))
        platform.thumbnailLoader.unreadableTimesMillis += List(8) { it * 12_500L }

        robot.setContent { TestVideoTrimScreen(platform, theme = TestTheme) }
            .setStartTime(30_000f)
            .setEndTime(60_000f)
            .clickText("Use this part")
            .assertColorsVisible(
                listOf(
                    TestTheme.backgroundColor,
                    TestTheme.contentColor,
                    TestTheme.secondaryContentColor,
                    TestTheme.errorColor,
                    TestTheme.timelineBackgroundColor,
                    TestTheme.selectionColor,
                    TestTheme.selectionGripColor,
                    TestTheme.playheadColor,
                    TestTheme.playButtonBackgroundColor,
                    TestTheme.playButtonIconColor,
                ),
            )
    }

    @Test
    fun theme_colorsTheProgress() = runScreenTest { robot ->
        platform.trimmer.reportedProgress = 0.5f

        robot.setContent { TestVideoTrimScreen(platform, theme = TestTheme) }
            .clickText("Use this part")
            .assertColorsVisible(listOf(TestTheme.selectionColor, TestTheme.timelineBackgroundColor))
            .assertProgressShown(0.5f)
    }

    @Test
    fun confirm_whenTheResultWasTooLarge_saysThatItIsMadeSmaller() = runScreenTest { robot ->
        platform.trimmer.reportedProgress = 0.1f
        platform.trimmer.reportedAttempt = 2

        robot.setContent { TestVideoTrimScreen(platform) }
            .clickText("Use this part")
            .assertTextShown("Too large, making it smaller, 10%")
    }

    @Test
    fun openScreen_beforeTheFirstPicture_showsAnIndicator() = runScreenTest { robot ->
        val seekGate = CompletableDeferred<Unit>()
        platform.player.seekGate = seekGate
        robot.setContent { TestVideoTrimScreen(platform) }.assertLoadingShown()

        seekGate.complete(Unit)

        robot.waitForIdle().assertLoadingHidden()
    }

    @Test
    fun timeline_inARightToLeftLanguage_stillRunsFromLeftToRight() = runScreenTest { robot ->
        robot.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { TestVideoTrimScreen(platform) }
        }
            .assertStartHandleIsLeftOfEndHandle()
            .assertTextIsLeftOf(leftText = "0:00.0", rightText = "1:40.0")
    }

    @Test
    fun loading_showsAnIndicator() = runScreenTest { robot ->
        platform.trimmer.isMetadataLoading = true

        robot.setContent { TestVideoTrimScreen(platform) }.assertLoadingShown()
    }

    @Test
    fun secondFinger_duringAHandleDrag_startsAZoomAndEndsTheDrag() = runScreenTest { robot ->
        robot.stopClock()
            .setContent { TestVideoTrimScreen(platform) }
            .advanceFrames()
            .clickIcon("Play selection")
            .advanceFrames()
            .holdStartHandleAfterDrag(DRAG_PIXELS)
            .putSecondFingerOnTimeline()
            .advanceFrames()

        assertTrue(platform.player.isPlaying)
    }

    @Test
    fun dragZoomedTimeline_withTwoFingers_movesItToTheStart() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }
            .waitForIdle()
            .zoomIntoMiddle()
            .dragTimelineToTheStartWithTwoFingers()
            .assertStartTime(0f)

        assertFalse(platform.player.isPlaying)
    }

    @Test
    fun setHandleTime_withScreenReader_movesTheHandle() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }
            .setStartTime(10_000f)
            .setEndTime(30_000f)
            .assertSpokenTimeShown("0:10.0")
            .assertSpokenTimeShown("0:30.0")
            .assertTextShown("Selected 0:20.0")
    }

    @Test
    fun selectTooMuch_showsWhichLimitAndDisablesTheButton() = runScreenTest { robot ->
        robot.setContent {
            TestVideoTrimScreen(platform, VideoTrimLimits(maxSizeBytes = 2_000_000, maxDurationMillis = 60_000))
        }
            .setEndTime(55_000f)
            .assertTextShown("This part is too large, choose a shorter one")
            .assertButtonDisabled("Use this part")
            .setEndTime(70_000f)
            .assertTextShown("Choose 60 seconds or less")
            .setEndTime(20_000f)
            .assertButtonEnabled("Use this part")
    }

    @Test
    fun confirm_showsProgressAndCanBeCancelled() = runScreenTest { robot ->
        platform.trimmer.reportedProgress = 0.42f

        robot.setContent { TestVideoTrimScreen(platform) }
            .clickText("Use this part")
            .assertTextShown("Preparing the video, 42%")
            .clickText("Cancel")
            .assertTextShown("Use this part")
    }

    @Test
    fun confirm_whenItFails_offersAnotherTry() = runScreenTest { robot ->
        val success = VideoTrimResult.Success("/videos/new.mp4", 1_000, 0, 100_000, testVideoMetadata())
        val results = mutableListOf<VideoTrimResult.Success>()
        platform.trimmer.result = VideoTrimResult.Failed(IllegalStateException("No encoder"))
        robot.setContent { TestVideoTrimScreen(platform, onTrimmed = results::add) }
            .clickText("Use this part")
            .assertTextShown("The video could not be trimmed")

        platform.trimmer.result = success
        robot.clickText("Try again").waitForIdle()

        assertEquals(listOf(success), results)
    }

    @Test
    fun openScreen_withUnreadableFile_offersAnotherTry() = runScreenTest { robot ->
        platform.trimmer.metadata = null
        robot.setContent { TestVideoTrimScreen(platform) }.assertTextShown("The video could not be opened")

        platform.trimmer.metadata = testVideoMetadata()

        robot.clickText("Try again").assertTextShown("Selected 1:40.0")
    }

    @Test
    fun openScreen_onDesktop_showsUnsupported() = runScreenTest { robot ->
        robot.setContent {
            VideoTrimScreen(
                sourcePath = "/videos/source.mp4",
                limits = VideoTrimLimits(),
                texts = TestTexts,
                onTrimmed = {},
                onClose = {},
            )
        }
            .assertTextShown("Trimming works on Android and iOS")
    }

    @Test
    fun readTrimmer_onDesktop_isUnsupported() = runScreenTest { robot ->
        var trimmer: VideoTrimmer? = null
        robot.setContent { trimmer = rememberVideoTrimmer() }

        assertEquals(false, trimmer?.isSupported)
    }

    @Test
    fun close_reportsTheTap() = runScreenTest { robot ->
        var closeCount = 0
        robot.setContent { TestVideoTrimScreen(platform, onClose = { closeCount++ }) }.clickIcon("Close")

        assertEquals(1, closeCount)
    }

    @Test
    fun appGoesToTheBackground_pausesTheVideo() = runScreenTest { robot ->
        val lifecycleOwner = TestLifecycleOwner()
        robot.stopClock()
            .setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) { TestVideoTrimScreen(platform) }
            }
            .advanceFrames()
            .clickIcon("Play selection")
            .advanceFrames()

        runOnIdle { lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
        assertTrue(platform.player.isPlaying)
        runOnIdle { lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP) }

        assertFalse(platform.player.isPlaying)
    }

    @Test
    fun removeScreen_releasesPlayerAndThumbnails() = runScreenTest { robot ->
        var isScreenVisible by mutableStateOf(true)
        robot.setContent { if (isScreenVisible) TestVideoTrimScreen(platform) }.waitForIdle()

        isScreenVisible = false
        robot.waitForIdle()

        assertTrue(platform.player.isReleased)
        assertTrue(platform.thumbnailLoader.isReleased)
    }

    @Test
    fun everyButtonAndHandle_isLargeEnoughToTouch() = runScreenTest { robot ->
        robot.setContent { TestVideoTrimScreen(platform) }.assertButtonsAndHandlesAreLargeEnoughToTouch()
    }

    private fun runScreenTest(testBody: suspend ComposeUiTest.(robot: VideoTrimScreenRobot) -> Unit) =
        runDesktopComposeUiTest(width = SCREEN_WIDTH, height = SCREEN_HEIGHT) { testBody(VideoTrimScreenRobot(this)) }

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }
}
