package core.videotrim

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import core.videotrim.fake.FakeVideoTrimPlatform
import core.videotrim.fake.FakeVideoTrimmer
import core.videotrim.fake.testVideoMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred

/** The timeline is 600 px wide with its handles, so one second of the 100 second test video is 5.6 px. */
@OptIn(ExperimentalTestApi::class)
class VideoTrimScreenTest {
    private val platform = FakeVideoTrimPlatform()

    @Test
    fun openScreen_showsTheSelectionAndItsSize() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }

        onNodeWithText("Trim video").assertIsDisplayed()
        onNodeWithText("Selected 1:40.0").assertIsDisplayed()
        onNodeWithText("About 101.6 MB").assertIsDisplayed()
        onNodeWithText("Use this part").assertIsEnabled()
        onNodeWithText("0:00.0").assertIsDisplayed()
        onNodeWithText("1:40.0").assertIsDisplayed()
    }

    @Test
    fun dragStartHandle_movesOnlyTheStart() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }

        startHandle().performTouchInput { dragHorizontally(DRAG_PIXELS) }

        assertTimeNear(DRAG_MILLIS, startHandle())
        assertTimeNear(VIDEO_MILLIS, endHandle())
        assertEquals(startHandle().timeMillis().toLong(), platform.player.seekTimesMillis.last())
    }

    @Test
    fun dragEndHandle_movesOnlyTheEnd() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }

        endHandle().performTouchInput { dragHorizontally(-DRAG_PIXELS) }

        assertTimeNear(0f, startHandle())
        assertTimeNear(VIDEO_MILLIS - DRAG_MILLIS, endHandle())
    }

    @Test
    fun dragHandle_duringPlayback_playsAgainAfterTheFingerIsLifted() = runScreenTest {
        mainClock.autoAdvance = false
        setContent { TestVideoTrimScreen(platform) }
        mainClock.advanceTimeBy(FRAMES_MILLIS)
        onNodeWithContentDescription("Play selection").performClick()
        mainClock.advanceTimeBy(FRAMES_MILLIS)
        assertTrue(platform.player.isPlaying)

        startHandle().performTouchInput {
            down(center)
            repeat(DRAG_STEP_COUNT) { moveBy(Offset(DRAG_PIXELS / DRAG_STEP_COUNT, 0f)) }
        }
        mainClock.advanceTimeBy(FRAMES_MILLIS)
        assertFalse(platform.player.isPlaying)

        startHandle().performTouchInput { up() }
        mainClock.advanceTimeBy(FRAMES_MILLIS)
        assertTrue(platform.player.isPlaying)
    }

    @Test
    fun tapHandle_doesNotMoveIt() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }

        startHandle().performTouchInput {
            down(centerRight)
            moveBy(Offset(1f, 0f))
            up()
        }

        assertEquals(0f, startHandle().timeMillis())
    }

    @Test
    fun tapSelection_playsFromThere() = runScreenTest {
        mainClock.autoAdvance = false
        setContent { TestVideoTrimScreen(platform) }
        mainClock.advanceTimeBy(FRAMES_MILLIS)

        startHandle().performTouchInput {
            down(center + Offset(HANDLE_PIXELS / 2 + TIMELINE_CONTENT_PIXELS / 2, 0f))
            up()
        }
        mainClock.advanceTimeBy(FRAMES_MILLIS)

        assertTrue(platform.player.isPlaying)
        assertEquals(VIDEO_MILLIS / 2, platform.player.seekTimesMillis.last().toFloat(), absoluteTolerance = TIME_TOLERANCE)
        onNodeWithContentDescription("Pause").performClick()
        mainClock.advanceTimeBy(FRAMES_MILLIS)
        assertFalse(platform.player.isPlaying)
    }

    @Test
    fun pinchTimeline_zoomsInAndLoadsOnlyVisibleThumbnails() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }
        waitForIdle()
        val timesOfWholeVideo = platform.thumbnailLoader.loadedTimesMillis.toList()
        assertEquals(List(8) { it * 12_500L }, timesOfWholeVideo)

        zoomIntoMiddle()

        onAllNodesWithContentDescription("Start of the selection").assertNone()
        onAllNodesWithContentDescription("End of the selection").assertNone()
        val timesAfterZoom = platform.thumbnailLoader.loadedTimesMillis - timesOfWholeVideo.toSet()
        assertTrue(timesAfterZoom.isNotEmpty())
        assertTrue(timesAfterZoom.all { it in 20_000..80_000 }, "Loaded $timesAfterZoom")
    }

    @Test
    fun dragZoomedTimeline_movesItToTheStart() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }
        waitForIdle()
        zoomIntoMiddle()

        repeat(DRAGS_TO_THE_START) {
            onNodeWithContentDescription("Video preview").performTouchInput {
                down(timelineMiddle() - Offset(DRAG_PIXELS, 0f))
                repeat(DRAG_STEP_COUNT) { moveBy(Offset(DRAG_PIXELS * 2 / DRAG_STEP_COUNT, 0f)) }
                up()
            }
        }

        startHandle().assertIsDisplayed()
        assertFalse(platform.player.isPlaying)
        assertEquals(0f, startHandle().timeMillis())
    }

    @Test
    fun theme_colorsEveryPartOfTheScreen() = runScreenTest {
        platform.trimmer.result = VideoTrimResult.Failed(IllegalStateException("No encoder"))
        platform.thumbnailLoader.unreadableTimesMillis += List(8) { it * 12_500L }
        setContent { TestVideoTrimScreen(platform, theme = TestTheme) }
        startHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(30_000f) }
        endHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(60_000f) }
        onNodeWithText("Use this part").performClick()

        assertColorsVisible(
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
    fun theme_colorsTheProgress() = runScreenTest {
        platform.trimmer.reportedProgress = 0.5f
        setContent { TestVideoTrimScreen(platform, theme = TestTheme) }

        onNodeWithText("Use this part").performClick()

        assertColorsVisible(listOf(TestTheme.selectionColor, TestTheme.timelineBackgroundColor))
        val progress = onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.5f, 0f..1f)))
        progress.assertIsDisplayed()
    }

    @Test
    fun confirm_whenTheResultWasTooLarge_saysThatItIsMadeSmaller() = runScreenTest {
        platform.trimmer.reportedProgress = 0.1f
        platform.trimmer.reportedAttempt = 2
        setContent { TestVideoTrimScreen(platform) }

        onNodeWithText("Use this part").performClick()

        onNodeWithText("Too large, making it smaller, 10%").assertIsDisplayed()
    }

    @Test
    fun openScreen_beforeTheFirstPicture_showsAnIndicator() = runScreenTest {
        val seekGate = CompletableDeferred<Unit>()
        platform.player.seekGate = seekGate
        setContent { TestVideoTrimScreen(platform) }
        val indicator = onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
        indicator.assertIsDisplayed()

        seekGate.complete(Unit)
        waitForIdle()

        indicator.assertDoesNotExist()
    }

    @Test
    fun timeline_inARightToLeftLanguage_stillRunsFromLeftToRight() = runScreenTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { TestVideoTrimScreen(platform) }
        }

        val startLeft = startHandle().fetchSemanticsNode().boundsInRoot.left
        val endLeft = endHandle().fetchSemanticsNode().boundsInRoot.left
        assertTrue(startLeft < endLeft, "The start is at $startLeft and the end at $endLeft")
        val firstTimeLeft = onNodeWithText("0:00.0").fetchSemanticsNode().boundsInRoot.left
        val lastTimeLeft = onNodeWithText("1:40.0").fetchSemanticsNode().boundsInRoot.left
        assertTrue(firstTimeLeft < lastTimeLeft)
    }

    @Test
    fun loading_showsAnIndicator() = runScreenTest {
        platform.trimmer.isMetadataLoading = true
        setContent { TestVideoTrimScreen(platform) }

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }

    @Test
    fun secondFinger_duringAHandleDrag_startsAZoomAndEndsTheDrag() = runScreenTest {
        mainClock.autoAdvance = false
        setContent { TestVideoTrimScreen(platform) }
        mainClock.advanceTimeBy(FRAMES_MILLIS)
        onNodeWithContentDescription("Play selection").performClick()
        mainClock.advanceTimeBy(FRAMES_MILLIS)

        startHandle().performTouchInput {
            down(center)
            repeat(DRAG_STEP_COUNT) { moveBy(Offset(DRAG_PIXELS / DRAG_STEP_COUNT, 0f)) }
            down(1, center + Offset(TIMELINE_CONTENT_PIXELS / 2, 0f))
            moveBy(1, Offset(1f, 0f))
        }
        mainClock.advanceTimeBy(FRAMES_MILLIS)

        assertTrue(platform.player.isPlaying)
    }

    @Test
    fun dragZoomedTimeline_withTwoFingers_movesItToTheStart() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }
        waitForIdle()
        zoomIntoMiddle()

        repeat(2 * DRAGS_TO_THE_START) {
            onNodeWithContentDescription("Video preview").performTouchInput {
                down(0, timelineMiddle() - Offset(DRAG_PIXELS, 0f))
                down(1, timelineMiddle())
                repeat(DRAG_STEP_COUNT) {
                    updatePointerBy(0, Offset(DRAG_PIXELS / DRAG_STEP_COUNT, 0f))
                    updatePointerBy(1, Offset(DRAG_PIXELS / DRAG_STEP_COUNT, 0f))
                    move()
                }
                up(0)
                up(1)
            }
        }

        assertEquals(0f, startHandle().timeMillis())
        assertFalse(platform.player.isPlaying)
    }

    @Test
    fun setHandleTime_withScreenReader_movesTheHandle() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }

        startHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(10_000f) }
        endHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(30_000f) }

        onNode(hasStateDescription("0:10.0")).assertIsDisplayed()
        onNode(hasStateDescription("0:30.0")).assertIsDisplayed()
        onNodeWithText("Selected 0:20.0").assertIsDisplayed()
    }

    @Test
    fun selectTooMuch_showsWhichLimitAndDisablesTheButton() = runScreenTest {
        setContent {
            TestVideoTrimScreen(platform, VideoTrimLimits(maxSizeBytes = 2_000_000, maxDurationMillis = 60_000))
        }

        endHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(55_000f) }
        onNodeWithText("This part is too large, choose a shorter one").assertIsDisplayed()
        onNodeWithText("Use this part").assertIsNotEnabled()

        endHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(70_000f) }
        onNodeWithText("Choose 60 seconds or less").assertIsDisplayed()

        endHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(20_000f) }
        onNodeWithText("Use this part").assertIsEnabled()
    }

    @Test
    fun confirm_showsProgressAndCanBeCancelled() = runScreenTest {
        platform.trimmer.reportedProgress = 0.42f
        setContent { TestVideoTrimScreen(platform) }

        onNodeWithText("Use this part").performClick()
        onNodeWithText("Preparing the video, 42%").assertIsDisplayed()

        onNodeWithText("Cancel").performClick()
        onNodeWithText("Use this part").assertIsDisplayed()
    }

    @Test
    fun confirm_whenItFails_offersAnotherTry() = runScreenTest {
        val success = VideoTrimResult.Success("/videos/new.mp4", 1_000, 0, 100_000, testVideoMetadata())
        val results = mutableListOf<VideoTrimResult.Success>()
        platform.trimmer.result = VideoTrimResult.Failed(IllegalStateException("No encoder"))
        setContent { TestVideoTrimScreen(platform, onTrimmed = results::add) }

        onNodeWithText("Use this part").performClick()
        onNodeWithText("The video could not be trimmed").assertIsDisplayed()

        platform.trimmer.result = success
        onNodeWithText("Try again").performClick()
        waitForIdle()
        assertEquals(listOf(success), results)
    }

    @Test
    fun openScreen_withUnreadableFile_offersAnotherTry() = runScreenTest {
        platform.trimmer.metadata = null
        setContent { TestVideoTrimScreen(platform) }
        onNodeWithText("The video could not be opened").assertIsDisplayed()

        platform.trimmer.metadata = testVideoMetadata()
        onNodeWithText("Try again").performClick()

        onNodeWithText("Selected 1:40.0").assertIsDisplayed()
    }

    @Test
    fun openScreen_onDesktop_showsUnsupported() = runScreenTest {
        setContent {
            VideoTrimScreen(
                sourcePath = "/videos/source.mp4",
                limits = VideoTrimLimits(),
                texts = TestTexts,
                onTrimmed = {},
                onClose = {},
            )
        }

        onNodeWithText("Trimming works on Android and iOS").assertIsDisplayed()
    }

    @Test
    fun readTrimmer_onDesktop_isUnsupported() = runScreenTest {
        var trimmer: VideoTrimmer? = null
        setContent { trimmer = rememberVideoTrimmer() }

        assertEquals(false, trimmer?.isSupported)
    }

    @Test
    fun close_reportsTheTap() = runScreenTest {
        var closeCount = 0
        setContent { TestVideoTrimScreen(platform, onClose = { closeCount++ }) }

        onNodeWithContentDescription("Close").performClick()

        assertEquals(1, closeCount)
    }

    @Test
    fun appGoesToTheBackground_pausesTheVideo() = runScreenTest {
        val lifecycleOwner = TestLifecycleOwner()
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) { TestVideoTrimScreen(platform) }
        }
        mainClock.advanceTimeBy(FRAMES_MILLIS)
        onNodeWithContentDescription("Play selection").performClick()
        mainClock.advanceTimeBy(FRAMES_MILLIS)

        runOnIdle { lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
        assertTrue(platform.player.isPlaying)
        runOnIdle { lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP) }

        assertFalse(platform.player.isPlaying)
    }

    @Test
    fun removeScreen_releasesPlayerAndThumbnails() = runScreenTest {
        var isScreenVisible by mutableStateOf(true)
        setContent { if (isScreenVisible) TestVideoTrimScreen(platform) }
        waitForIdle()

        isScreenVisible = false
        waitForIdle()

        assertTrue(platform.player.isReleased)
        assertTrue(platform.thumbnailLoader.isReleased)
    }

    @Test
    fun everyButtonAndHandle_isLargeEnoughToTouch() = runScreenTest {
        setContent { TestVideoTrimScreen(platform) }

        val buttons = onAllNodes(hasClickAction()).fetchSemanticsNodes()
        val handles = listOf(startHandle(), endHandle()).map { it.fetchSemanticsNode() }
        assertTrue(buttons.size >= 3)
        (buttons + handles).forEach { node ->
            val minimumPixels = with(density) { 48.dp.roundToPx() }
            assertTrue(node.touchBoundsInRoot.width >= minimumPixels && node.touchBoundsInRoot.height >= minimumPixels, "$node")
        }
    }

    private fun ComposeUiTest.startHandle() = onNodeWithContentDescription("Start of the selection")

    private fun ComposeUiTest.endHandle() = onNodeWithContentDescription("End of the selection")

    private fun SemanticsNodeInteraction.timeMillis(): Float =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!.current // Every handle has a range.

    private fun assertTimeNear(expectedMillis: Float, handle: SemanticsNodeInteraction) =
        assertEquals(expectedMillis, handle.timeMillis(), absoluteTolerance = TIME_TOLERANCE)

    private fun TouchInjectionScope.dragHorizontally(pixels: Float) {
        down(center)
        repeat(DRAG_STEP_COUNT) { moveBy(Offset(pixels / DRAG_STEP_COUNT, 0f)) }
        up()
    }

    /** The timeline lies right below the video. */
    private fun TouchInjectionScope.timelineMiddle() = Offset(centerX, bottom + TIMELINE_MIDDLE_BELOW_VIDEO)

    private fun ComposeUiTest.assertColorsVisible(colors: List<Color>) {
        waitForIdle()
        val pixels = onRoot().captureToImage().toPixelMap()
        val visibleColors = (0 until pixels.height).flatMapTo(mutableSetOf()) { y -> (0 until pixels.width).map { x -> pixels[x, y] } }
        assertEquals(emptyList(), colors.filterNot(visibleColors::contains))
    }

    private fun ComposeUiTest.zoomIntoMiddle() {
        onNodeWithContentDescription("Video preview").performTouchInput {
            pinch(
                start0 = timelineMiddle() - Offset(50f, 0f),
                end0 = timelineMiddle() - Offset(150f, 0f),
                start1 = timelineMiddle() + Offset(50f, 0f),
                end1 = timelineMiddle() + Offset(150f, 0f),
            )
        }
        waitForIdle()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertNone() =
        assertEquals(0, fetchSemanticsNodes().size)

    private fun runScreenTest(testBody: suspend ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = SCREEN_WIDTH, height = SCREEN_HEIGHT) { testBody() }

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    private companion object {
        const val SCREEN_WIDTH = 632
        const val SCREEN_HEIGHT = 900
        const val HANDLE_PIXELS = 20f
        const val TIMELINE_CONTENT_PIXELS = 560f
        const val TIMELINE_MIDDLE_BELOW_VIDEO = 44f
        const val VIDEO_MILLIS = 100_000f
        const val DRAG_PIXELS = 140f
        const val DRAG_MILLIS = 25_000f
        const val DRAG_STEP_COUNT = 10
        const val DRAGS_TO_THE_START = 4
        const val TIME_TOLERANCE = 1_500f
        const val FRAMES_MILLIS = 100L
    }
}
