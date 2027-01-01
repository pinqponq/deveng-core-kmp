package core.presentation.motion

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import core.presentation.component.CustomButton
import core.presentation.component.CustomIconButton
import core.presentation.haptics.fake.FakeHapticFeedback
import core.util.debouncedCombinedClickable
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_ic_arrow_next
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class PressFeedbackTest {

    private val hapticFeedback = FakeHapticFeedback()
    private var clickCount = 0
    private var longClickCount = 0

    @Test
    fun pressPressClickable_withFeedback_shrinksContent() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox() }

        pressAndSettle()

        assertEquals(PRESSED_SIZE, drawnWidthDp(), absoluteTolerance = SIZE_TOLERANCE)
    }

    @Test
    fun pressPressClickable_withoutFeedback_keepsSizeAndStaysSilent() = runDesktopComposeUiTest {
        setFeedbackContent(pressFeedback = PressFeedback()) { PressClickableBox() }

        pressAndSettle()
        val pressedWidth = drawnWidthDp()
        releaseTouch()
        tapElement()

        assertEquals(FULL_SIZE, pressedWidth, absoluteTolerance = SIZE_TOLERANCE)
        assertEquals(emptyList(), hapticFeedback.performedTypes.filter { it == HapticFeedbackType.VirtualKey })
    }

    @Test
    fun pressPressClickable_nearTheEdgeWithSmallMove_stillClicks() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox() }

        pressNearTheEdgeWithSmallMove()

        assertEquals(1, clickCount)
    }

    @Test
    fun tapPressClickable_withHaptic_playsOneTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox() }

        tapElement()

        assertEquals(1, clickCount)
        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes)
    }

    @Test
    fun tapPressClickable_withoutShape_playsOneTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox(shape = null) }

        tapElement()

        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes)
    }

    @Test
    fun tapPressClickable_withoutShapeAndWithReduceMotion_playsOneTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent {
            CompositionLocalProvider(LocalReduceMotion provides true) { PressClickableBox(shape = null) }
        }

        tapElement()

        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes)
    }

    @Test
    fun pressPressClickable_withoutShapeAndWithReduceMotion_dimsAtFullSize() = runDesktopComposeUiTest {
        setFeedbackContent {
            CompositionLocalProvider(LocalReduceMotion provides true) { PressClickableBox(shape = null) }
        }
        val restingColor = centerColor()

        pressAndSettle()

        assertEquals(FULL_SIZE, drawnWidthDp(), absoluteTolerance = SIZE_TOLERANCE)
        assertNotEquals(restingColor, centerColor())
    }

    @Test
    fun pressPressClickable_withoutShapeAndWithMotion_doesNotDim() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox(shape = null) }
        val restingColor = centerColor()

        pressAndSettle()

        assertEquals(restingColor, centerColor())
    }

    @Test
    fun tapPressClickableTwice_withinDebounce_clicksOnce() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox(debounceMillis = DEBOUNCE_MILLIS) }

        tapElement()
        tapElement()

        assertEquals(1, clickCount)
    }

    @Test
    fun tapPressClickableAgain_afterDebounce_clicksTwice() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox(debounceMillis = DEBOUNCE_MILLIS) }

        tapElement()
        mainClock.advanceTimeBy(DEBOUNCE_MILLIS * 2)
        tapElement()

        assertEquals(2, clickCount)
    }

    @Test
    fun tapPressClickableTwice_withoutDebounce_clicksTwice() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox() }

        tapElement()
        tapElement()

        assertEquals(2, clickCount)
    }

    @Test
    fun tapPressClickable_whenDisabled_doesNothing() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox(isEnabled = false) }

        tapElement()

        assertEquals(0, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun longPressPressClickable_onRelease_playsNoTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox() }

        pressAndSettle()
        releaseTouch()

        assertEquals(1, longClickCount)
        assertEquals(0, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes.filter { it == HapticFeedbackType.VirtualKey })
    }

    @Test
    fun holdPressClickable_withoutLongClick_clicksOnRelease() = runDesktopComposeUiTest {
        setFeedbackContent {
            Box(modifier = Modifier.size(FULL_SIZE.dp).testTag(ELEMENT_TAG).pressClickable { clickCount++ })
        }

        pressAndSettle()
        releaseTouch()

        assertEquals(1, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun holdCustomIconButton_clicksOnReleaseWithoutLongPressHaptic() = runDesktopComposeUiTest {
        setFeedbackContent(pressFeedback = PressFeedback()) { FeedbackIconButton() }

        pressAndSettle()
        releaseTouch()

        assertEquals(1, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun holdDebouncedClickable_withLongClick_callsOnlyTheLongClick() = runDesktopComposeUiTest {
        setFeedbackContent {
            Box(
                modifier = Modifier
                    .size(FULL_SIZE.dp)
                    .testTag(ELEMENT_TAG)
                    .debouncedCombinedClickable(onLongClick = { longClickCount++ }, onClick = { clickCount++ })
            )
        }

        pressAndSettle()
        releaseTouch()

        assertEquals(1, longClickCount)
        assertEquals(0, clickCount)
    }

    @Test
    fun holdPlainClickable_almostAsLongAsALongPress_staysSilent() = runDesktopComposeUiTest {
        setFeedbackContent { PlainClickableBox() }

        onNodeWithTag(ELEMENT_TAG).performTouchInput { down(center) }
        mainClock.advanceTimeBy(ALMOST_LONG_PRESS_MILLIS)
        releaseTouch()

        assertEquals(1, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun tapAfterLongPress_playsTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent { PressClickableBox() }

        pressAndSettle()
        releaseTouch()
        tapElement()

        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes.filter { it == HapticFeedbackType.VirtualKey })
    }

    @Test
    fun tapPlainClickable_withHaptic_playsTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent { PlainClickableBox() }

        tapElement()

        assertEquals(1, clickCount)
        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes)
    }

    @Test
    fun moveAwayFromPlainClickable_withHaptic_staysSilent() = runDesktopComposeUiTest {
        setFeedbackContent { PlainClickableBox() }

        onNodeWithTag(ELEMENT_TAG).performTouchInput {
            down(center)
            moveBy(Offset(x = width * 2f, y = 0f))
            up()
        }
        waitForIdle()

        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun customButton_withFeedback_shrinksAndPlaysTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent { FeedbackButton() }

        pressAndSettle()
        val pressedWidth = drawnWidthDp()
        releaseTouch()
        tapElement()

        assertEquals(PRESSED_SIZE, pressedWidth, absoluteTolerance = SIZE_TOLERANCE)
        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes)
    }

    @Test
    fun customButton_withoutFeedback_keepsSizeAndStaysSilent() = runDesktopComposeUiTest {
        setFeedbackContent(pressFeedback = PressFeedback()) { FeedbackButton() }

        pressAndSettle()
        val pressedWidth = drawnWidthDp()
        releaseTouch()
        tapElement()

        assertEquals(FULL_SIZE, pressedWidth, absoluteTolerance = SIZE_TOLERANCE)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun customIconButton_withFeedback_shrinksAndPlaysTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent { FeedbackIconButton() }

        pressAndSettle()
        val pressedWidth = drawnWidthDp()
        releaseTouch()
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        tapElement()

        assertEquals(PRESSED_SIZE, pressedWidth, absoluteTolerance = SIZE_TOLERANCE)
        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes.filter { it == HapticFeedbackType.VirtualKey })
    }

    @Test
    fun pressCustomButton_nearTheEdgeWithSmallMove_stillClicks() = runDesktopComposeUiTest {
        setFeedbackContent { FeedbackButton() }

        pressNearTheEdgeWithSmallMove()

        assertEquals(1, clickCount)
    }

    @Test
    fun pressCustomIconButton_nearTheEdgeWithSmallMove_stillClicks() = runDesktopComposeUiTest {
        setFeedbackContent { FeedbackIconButton() }

        pressNearTheEdgeWithSmallMove()

        assertEquals(1, clickCount)
    }

    @Test
    fun pressCustomButton_whileLoading_keepsSizeAndStaysSilent() = runDesktopComposeUiTest {
        setFeedbackContent { FeedbackButton(isLoading = true) }

        onNodeWithTag(ELEMENT_TAG).performTouchInput { down(center) }
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(SHORT_PRESS_MILLIS)
        val pressedWidth = drawnWidthDp()
        onNodeWithTag(ELEMENT_TAG).performTouchInput { up() }
        mainClock.advanceTimeBy(SHORT_PRESS_MILLIS)

        assertEquals(FULL_SIZE, pressedWidth, absoluteTolerance = SIZE_TOLERANCE)
        assertEquals(0, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun pressCustomIconButton_whenDisabled_keepsSizeAndStaysSilent() = runDesktopComposeUiTest {
        setFeedbackContent { FeedbackIconButton(isEnabled = false) }

        onNodeWithTag(ELEMENT_TAG).performTouchInput { down(center) }
        mainClock.advanceTimeBy(SHORT_PRESS_MILLIS)
        val pressedWidth = drawnWidthDp()
        releaseTouch()

        assertEquals(FULL_SIZE, pressedWidth, absoluteTolerance = SIZE_TOLERANCE)
        assertEquals(0, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Test
    fun tapPlainClickable_insideTwoProviders_playsOneTapHaptic() = runDesktopComposeUiTest {
        setFeedbackContent {
            ProvidePressFeedback(pressFeedback = PressFeedback(isHapticEnabled = true)) { PlainClickableBox() }
        }

        tapElement()

        assertEquals(TAP_HAPTIC, hapticFeedback.performedTypes)
    }

    @Test
    fun tapPlainClickable_whenInnerProviderTurnsHapticOff_staysSilent() = runDesktopComposeUiTest {
        setFeedbackContent {
            ProvidePressFeedback(pressFeedback = PressFeedback()) { PlainClickableBox() }
        }

        tapElement()

        assertEquals(1, clickCount)
        assertEquals(emptyList(), hapticFeedback.performedTypes)
    }

    @Composable
    private fun PlainClickableBox() {
        Box(modifier = Modifier.size(FULL_SIZE.dp).testTag(ELEMENT_TAG).clickable { clickCount++ })
    }

    @Composable
    private fun FeedbackButton(isLoading: Boolean = false) {
        CustomButton(
            modifier = Modifier.size(FULL_SIZE.dp).testTag(ELEMENT_TAG),
            containerColor = Color.Red,
            contentColor = Color.Red,
            shape = RoundedCornerShape(0.dp),
            text = "",
            isLoading = isLoading,
            onClick = { clickCount++ }
        )
    }

    @Composable
    private fun FeedbackIconButton(isEnabled: Boolean = true) {
        CustomIconButton(
            modifier = Modifier.testTag(ELEMENT_TAG),
            isEnabled = isEnabled,
            buttonSize = FULL_SIZE.dp,
            backgroundColor = Color.Red,
            iconTint = Color.Red,
            icon = Res.drawable.shared_ic_arrow_next,
            iconDescription = "",
            onClick = { clickCount++ }
        )
    }

    @Composable
    private fun PressClickableBox(isEnabled: Boolean = true, shape: Shape? = CircleShape, debounceMillis: Long = 0L) {
        Box(
            modifier = Modifier
                .size(FULL_SIZE.dp)
                .testTag(ELEMENT_TAG)
                .pressClickable(
                    shape = shape,
                    enabled = isEnabled,
                    debounceMillis = debounceMillis,
                    onLongClick = { longClickCount++ },
                    onClick = { clickCount++ }
                )
        ) {
            Box(modifier = Modifier.size(FULL_SIZE.dp).background(Color.Red))
        }
    }

    private fun ComposeUiTest.setFeedbackContent(
        pressFeedback: PressFeedback = PressFeedback(pressedScale = PRESSED_SCALE, isHapticEnabled = true),
        content: @Composable () -> Unit
    ) {
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalHapticFeedback provides hapticFeedback) {
                    ProvidePressFeedback(pressFeedback = pressFeedback, content = content)
                }
            }
        }
    }

    private fun ComposeUiTest.pressNearTheEdgeWithSmallMove() {
        onNodeWithTag(ELEMENT_TAG).performTouchInput { down(Offset(x = 1f, y = centerY)) }
        mainClock.advanceTimeBy(SHORT_PRESS_MILLIS)
        onNodeWithTag(ELEMENT_TAG).performTouchInput {
            moveBy(Offset(x = 0f, y = 1f))
            up()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.pressAndSettle() {
        onNodeWithTag(ELEMENT_TAG).performTouchInput { down(center) }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
    }

    private fun ComposeUiTest.releaseTouch() {
        onNodeWithTag(ELEMENT_TAG).performTouchInput { up() }
        waitForIdle()
    }

    private fun ComposeUiTest.tapElement() {
        onNodeWithTag(ELEMENT_TAG).performTouchInput { click() }
        waitForIdle()
    }

    /** Width of the red element in the middle row of the picture, so it also sees a shrink that only affects drawing. */
    private fun ComposeUiTest.drawnWidthDp(): Float {
        val image = onRoot().captureToImage().toPixelMap()
        val centerRow = (FULL_SIZE / 2 * density.density).toInt()
        val redPixelCount = (0 until image.width).count { x ->
            val color = image[x, centerRow]
            color.red > 0.5f && color.green < 0.5f && color.alpha > 0.5f
        }
        return redPixelCount / density.density
    }

    private fun ComposeUiTest.centerColor(): Color {
        val image = onRoot().captureToImage().toPixelMap()
        val centerPx = (FULL_SIZE / 2 * density.density).toInt()
        return image[centerPx, centerPx]
    }

    private companion object {
        const val ELEMENT_TAG = "element"
        const val FULL_SIZE = 100f
        const val PRESSED_SCALE = 0.8f
        const val PRESSED_SIZE = 80f
        const val SIZE_TOLERANCE = 1.5f
        const val SETTLE_MILLIS = 1_000L
        const val SHORT_PRESS_MILLIS = 200L
        // A long press takes 500 ms, and a press in a scrollable list can be reported up to 100 ms late.
        const val ALMOST_LONG_PRESS_MILLIS = 450L
        const val DEBOUNCE_MILLIS = 600L
        val TAP_HAPTIC = listOf(HapticFeedbackType.VirtualKey)
    }
}
