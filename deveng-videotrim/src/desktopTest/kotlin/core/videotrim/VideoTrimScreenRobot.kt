package core.videotrim

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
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
import androidx.compose.ui.unit.dp
import core.testing.ScreenRobot
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The timeline is 600 px wide with its handles, so one second of the 100 second test video is 5.6 px. */
@OptIn(ExperimentalTestApi::class)
internal class VideoTrimScreenRobot(composeUiTest: ComposeUiTest) : ScreenRobot<Nothing>(composeUiTest) {

    fun setContent(content: @Composable () -> Unit) = apply { composeUiTest.setContent(content) }

    /** From here on time passes only in [advanceFrames], so that playback does not keep the test waiting. */
    fun stopClock() = apply { composeUiTest.mainClock.autoAdvance = false }

    fun advanceFrames() = apply { composeUiTest.mainClock.advanceTimeBy(FRAMES_MILLIS) }

    fun waitForIdle() = apply { composeUiTest.waitForIdle() }

    fun clickText(text: String) = apply { composeUiTest.onNodeWithText(text).performClick() }

    fun clickIcon(description: String) = apply { composeUiTest.onNodeWithContentDescription(description).performClick() }

    fun dragStartHandle(pixels: Float) = apply { startHandle().performTouchInput { dragHorizontally(pixels) } }

    fun dragEndHandle(pixels: Float) = apply { endHandle().performTouchInput { dragHorizontally(pixels) } }

    fun holdStartHandleAfterDrag(pixels: Float) = apply {
        startHandle().performTouchInput {
            down(center)
            moveInSteps(pixels)
        }
    }

    fun releaseStartHandle() = apply { startHandle().performTouchInput { up() } }

    fun tapStartHandle() = apply {
        startHandle().performTouchInput {
            down(centerRight)
            moveBy(Offset(1f, 0f))
            up()
        }
    }

    fun tapTimelineMiddle() = apply {
        startHandle().performTouchInput {
            down(center + Offset(HANDLE_PIXELS / 2 + TIMELINE_CONTENT_PIXELS / 2, 0f))
            up()
        }
    }

    fun putSecondFingerOnTimeline() = apply {
        startHandle().performTouchInput {
            down(1, center + Offset(TIMELINE_CONTENT_PIXELS / 2, 0f))
            moveBy(1, Offset(1f, 0f))
        }
    }

    fun setStartTime(timeMillis: Float) = apply { startHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(timeMillis) } }

    fun setEndTime(timeMillis: Float) = apply { endHandle().performSemanticsAction(SemanticsActions.SetProgress) { it(timeMillis) } }

    fun zoomIntoMiddle() = apply {
        videoPicture().performTouchInput {
            pinch(
                start0 = timelineMiddle() - Offset(50f, 0f),
                end0 = timelineMiddle() - Offset(150f, 0f),
                start1 = timelineMiddle() + Offset(50f, 0f),
                end1 = timelineMiddle() + Offset(150f, 0f),
            )
        }
        composeUiTest.waitForIdle()
    }

    fun dragTimelineToTheStart() = apply {
        repeat(DRAGS_TO_THE_START) {
            videoPicture().performTouchInput {
                down(timelineMiddle() - Offset(DRAG_PIXELS, 0f))
                moveInSteps(DRAG_PIXELS * 2)
                up()
            }
        }
    }

    fun dragTimelineToTheStartWithTwoFingers() = apply {
        repeat(2 * DRAGS_TO_THE_START) {
            videoPicture().performTouchInput {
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
    }

    fun assertTextShown(text: String) = apply { composeUiTest.onNodeWithText(text).assertIsDisplayed() }

    fun assertButtonEnabled(text: String) = apply { composeUiTest.onNodeWithText(text).assertIsEnabled() }

    fun assertButtonDisabled(text: String) = apply { composeUiTest.onNodeWithText(text).assertIsNotEnabled() }

    fun assertSpokenTimeShown(time: String) = apply { composeUiTest.onNode(hasStateDescription(time)).assertIsDisplayed() }

    fun assertStartTime(expectedMillis: Float) = apply { assertEquals(expectedMillis, startHandle().timeMillis()) }

    fun assertStartTimeIs(readTimeMillis: () -> Long) = apply { assertEquals(readTimeMillis(), startHandle().timeMillis().toLong()) }

    fun assertStartTimeNear(expectedMillis: Float) = apply { assertTimeNear(expectedMillis, startHandle().timeMillis()) }

    fun assertEndTimeNear(expectedMillis: Float) = apply { assertTimeNear(expectedMillis, endHandle().timeMillis()) }

    fun assertHandlesHidden() = apply {
        composeUiTest.onAllNodesWithContentDescription(TestTexts.startHandleDescription).assertCountEquals(0)
        composeUiTest.onAllNodesWithContentDescription(TestTexts.endHandleDescription).assertCountEquals(0)
    }

    fun assertStartHandleShown() = apply { startHandle().assertIsDisplayed() }

    fun assertStartHandleIsLeftOfEndHandle() = apply {
        val startLeft = startHandle().leftPixels()
        val endLeft = endHandle().leftPixels()
        assertTrue(startLeft < endLeft, "The start is at $startLeft and the end at $endLeft")
    }

    fun assertTextIsLeftOf(leftText: String, rightText: String) = apply {
        assertTrue(composeUiTest.onNodeWithText(leftText).leftPixels() < composeUiTest.onNodeWithText(rightText).leftPixels())
    }

    fun assertLoadingShown() = apply { loadingIndicator().assertIsDisplayed() }

    fun assertLoadingHidden() = apply { loadingIndicator().assertDoesNotExist() }

    fun assertProgressShown(progress: Float) = apply {
        composeUiTest.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(progress, 0f..1f))).assertIsDisplayed()
    }

    fun assertColorsVisible(colors: List<Color>) = apply {
        composeUiTest.waitForIdle()
        val pixels = composeUiTest.onRoot().captureToImage().toPixelMap()
        val visibleColors = (0 until pixels.height).flatMapTo(mutableSetOf()) { y -> (0 until pixels.width).map { x -> pixels[x, y] } }
        assertEquals(emptyList(), colors.filterNot(visibleColors::contains))
    }

    fun assertButtonsAndHandlesAreLargeEnoughToTouch() = apply {
        val buttons = composeUiTest.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        val handles = listOf(startHandle(), endHandle()).map { it.fetchSemanticsNode() }
        val minimumPixels = with(composeUiTest.density) { 48.dp.roundToPx() }

        assertTrue(buttons.size >= 3)
        (buttons + handles).forEach { node ->
            assertTrue(node.touchBoundsInRoot.width >= minimumPixels && node.touchBoundsInRoot.height >= minimumPixels, "$node")
        }
    }

    private fun startHandle() = composeUiTest.onNodeWithContentDescription(TestTexts.startHandleDescription)

    private fun endHandle() = composeUiTest.onNodeWithContentDescription(TestTexts.endHandleDescription)

    private fun videoPicture() = composeUiTest.onNodeWithContentDescription(TestTexts.videoDescription)

    private fun loadingIndicator() = composeUiTest.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))

    private fun SemanticsNodeInteraction.leftPixels(): Float = fetchSemanticsNode().boundsInRoot.left

    private fun SemanticsNodeInteraction.timeMillis(): Float =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!.current // Every handle has a range.

    private fun assertTimeNear(expectedMillis: Float, actualMillis: Float) =
        assertEquals(expectedMillis, actualMillis, absoluteTolerance = TIME_TOLERANCE)

    private fun TouchInjectionScope.dragHorizontally(pixels: Float) {
        down(center)
        moveInSteps(pixels)
        up()
    }

    private fun TouchInjectionScope.moveInSteps(pixels: Float) =
        repeat(DRAG_STEP_COUNT) { moveBy(Offset(pixels / DRAG_STEP_COUNT, 0f)) }

    /** The timeline lies right below the video. */
    private fun TouchInjectionScope.timelineMiddle() = Offset(centerX, bottom + TIMELINE_MIDDLE_BELOW_VIDEO)

    companion object {
        const val SCREEN_WIDTH = 632
        const val SCREEN_HEIGHT = 900
        const val VIDEO_MILLIS = 100_000f
        const val DRAG_PIXELS = 140f
        const val DRAG_MILLIS = 25_000f
        const val TIME_TOLERANCE = 1_500f
        private const val HANDLE_PIXELS = 20f
        private const val TIMELINE_CONTENT_PIXELS = 560f
        private const val TIMELINE_MIDDLE_BELOW_VIDEO = 44f
        private const val DRAG_STEP_COUNT = 10
        private const val DRAGS_TO_THE_START = 4
        private const val FRAMES_MILLIS = 100L
    }
}
