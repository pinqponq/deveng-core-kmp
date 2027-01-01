package core.presentation.component

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import core.presentation.theme.ButtonTheme
import core.presentation.theme.ComponentTheme
import core.presentation.theme.DefaultComponentTheme
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_ic_accept
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CustomButtonTest {

    @Test
    fun clickButton_whenNotLoading_sendsTheClick() = runDesktopComposeUiTest {
        var clickCount = 0
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(text = BUTTON_TEXT, onClick = { clickCount++ })
            }
        }

        onNodeWithText(BUTTON_TEXT).performClick()

        assertEquals(1, clickCount)
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
    }

    @Test
    fun setContent_whileLoading_showsTheProgressBeforeTheText() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(text = BUTTON_TEXT, isLoading = true, onClick = {})
            }
        }

        val progressRight = onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate), useUnmergedTree = true)
            .getUnclippedBoundsInRoot().right
        val textLeft = onNodeWithText(BUTTON_TEXT, useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertTrue(progressRight < textLeft, "The progress ends at $progressRight, after the text starts at $textLeft")
    }

    @Test
    fun clickButton_whileLoading_sendsNothing() = runDesktopComposeUiTest {
        var clickCount = 0
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(text = BUTTON_TEXT, isLoading = true, onClick = { clickCount++ })
            }
        }

        onNode(hasClickAction()).performClick()

        assertEquals(0, clickCount)
    }

    @Test
    fun setContent_whileLoadingAndEnabled_drawsTheProgressInTheContentColor() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(
                    text = BUTTON_TEXT,
                    isLoading = true,
                    contentColor = CONTENT_COLOR,
                    disabledContentColor = DISABLED_CONTENT_COLOR,
                    onClick = {}
                )
            }
        }
        mainClock.advanceTimeBy(PROGRESS_ANIMATION_MILLIS)

        val progressColors = findProgressColors()

        assertTrue(progressColors.any { it.isCloseTo(CONTENT_COLOR) })
        assertFalse(progressColors.any { it.isCloseTo(DISABLED_CONTENT_COLOR) })
    }

    @Test
    fun setContent_whileLoadingAndDisabled_drawsTheProgressInTheDisabledContentColor() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(
                    text = BUTTON_TEXT,
                    enabled = false,
                    isLoading = true,
                    contentColor = CONTENT_COLOR,
                    disabledContentColor = DISABLED_CONTENT_COLOR,
                    onClick = {}
                )
            }
        }
        mainClock.advanceTimeBy(PROGRESS_ANIMATION_MILLIS)

        val progressColors = findProgressColors()

        assertTrue(progressColors.any { it.isCloseTo(DISABLED_CONTENT_COLOR) })
        assertFalse(progressColors.any { it.isCloseTo(CONTENT_COLOR) })
    }

    @Test
    fun setContent_whileLoadingWithAThemeTrackColor_drawsTheRingInThatColor() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false, componentTheme = createComponentTheme(ButtonTheme(loadingIndicatorTrackColor = TRACK_COLOR))) {
                CustomButton(text = BUTTON_TEXT, isLoading = true, contentColor = CONTENT_COLOR, onClick = {})
            }
        }
        mainClock.advanceTimeBy(PROGRESS_ANIMATION_MILLIS)

        val progressColors = findProgressColors()

        assertTrue(progressColors.any { it.isCloseTo(TRACK_COLOR) })
    }

    @Test
    fun setContent_whileLoadingWithAThemeIndicatorSize_drawsTheIndicatorAtThatSize() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false, componentTheme = createComponentTheme(ButtonTheme(loadingIndicatorSize = INDICATOR_SIZE))) {
                CustomButton(text = BUTTON_TEXT, isLoading = true, onClick = {})
            }
        }

        val progressBounds = onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertEquals(INDICATOR_SIZE, progressBounds.right - progressBounds.left)
    }

    @Test
    fun setContent_whileLoadingWithTheTextCenteredByTheTheme_keepsTheTextAtTheButtonCenter() = runDesktopComposeUiTest {
        setContent {
            AppTheme(
                darkTheme = false,
                componentTheme = createComponentTheme(ButtonTheme(loadingIndicatorSize = INDICATOR_SIZE, isTextCenteredWhileLoading = true))
            ) {
                CustomButton(modifier = wideButtonModifier, text = BUTTON_TEXT, isLoading = true, onClick = {})
            }
        }

        val offset = findTextOffsetFromTheButtonCenter()

        assertTrue(abs(offset.value) < CENTER_TOLERANCE_DP, "The text center is $offset away from the button center")
    }

    @Test
    fun setContent_notLoadingWithTheTextCenteredByTheTheme_keepsTheTextAtTheButtonCenter() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false, componentTheme = createComponentTheme(ButtonTheme(isTextCenteredWhileLoading = true))) {
                CustomButton(text = BUTTON_TEXT, onClick = {})
            }
        }

        val offset = findTextOffsetFromTheButtonCenter()

        assertTrue(abs(offset.value) < CENTER_TOLERANCE_DP, "The text center is $offset away from the button center")
    }

    @Test
    fun setContent_whileLoadingByDefault_movesTheTextRightOfTheButtonCenter() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(text = BUTTON_TEXT, isLoading = true, onClick = {})
            }
        }

        val offset = findTextOffsetFromTheButtonCenter()

        assertTrue(offset.value > CENTER_TOLERANCE_DP, "The text center is only $offset right of the button center")
    }

    private fun ComposeUiTest.findTextOffsetFromTheButtonCenter(): Dp {
        val buttonBounds = onNode(hasClickAction()).getUnclippedBoundsInRoot()
        val textBounds = onNodeWithText(BUTTON_TEXT, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val buttonCenter = (buttonBounds.left + buttonBounds.right) / 2
        val textCenter = (textBounds.left + textBounds.right) / 2
        return textCenter - buttonCenter
    }

    @Test
    fun setContent_withLeadingIconSpacing_placesTheTextThatFarFromTheIcon() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(
                    modifier = wideButtonModifier,
                    text = BUTTON_TEXT,
                    leadingIcon = Res.drawable.shared_ic_accept,
                    leadingIconModifier = Modifier.size(LEADING_ICON_SIZE),
                    leadingIconContentDescription = LEADING_ICON_DESCRIPTION,
                    leadingIconSpacing = LEADING_ICON_SPACING,
                    onClick = {}
                )
            }
        }

        val iconRight = onNodeWithContentDescription(LEADING_ICON_DESCRIPTION, useUnmergedTree = true).getUnclippedBoundsInRoot().right
        val textLeft = onNodeWithText(BUTTON_TEXT, useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertEquals(LEADING_ICON_SPACING.value, (textLeft - iconRight).value, SPACING_TOLERANCE_DP)
    }

    @Test
    fun setContent_withoutLeadingIconSpacing_keepsTheDefaultSpacing() = runDesktopComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                CustomButton(
                    modifier = wideButtonModifier,
                    text = BUTTON_TEXT,
                    leadingIcon = Res.drawable.shared_ic_accept,
                    leadingIconModifier = Modifier.size(LEADING_ICON_SIZE),
                    leadingIconContentDescription = LEADING_ICON_DESCRIPTION,
                    onClick = {}
                )
            }
        }

        val iconRight = onNodeWithContentDescription(LEADING_ICON_DESCRIPTION, useUnmergedTree = true).getUnclippedBoundsInRoot().right
        val textLeft = onNodeWithText(BUTTON_TEXT, useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertEquals(DEFAULT_LEADING_ICON_SPACING.value, (textLeft - iconRight).value, SPACING_TOLERANCE_DP)
    }

    private fun createComponentTheme(buttonTheme: ButtonTheme): ComponentTheme = DefaultComponentTheme.copy(button = buttonTheme)

    private fun ComposeUiTest.findProgressColors(): List<Color> {
        val pixelMap = onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate), useUnmergedTree = true).captureToImage().toPixelMap()
        return (0 until pixelMap.width).flatMap { x -> (0 until pixelMap.height).map { y -> pixelMap[x, y] } }
    }

    private fun Color.isCloseTo(expected: Color): Boolean =
        abs(red - expected.red) < COLOR_TOLERANCE &&
            abs(green - expected.green) < COLOR_TOLERANCE &&
            abs(blue - expected.blue) < COLOR_TOLERANCE

    private companion object {
        const val BUTTON_TEXT = "Send code"
        const val PROGRESS_ANIMATION_MILLIS = 400L
        const val COLOR_TOLERANCE = 0.1f
        val CONTENT_COLOR = Color.Red
        val DISABLED_CONTENT_COLOR = Color.Blue
        val TRACK_COLOR = Color.Green
        const val CENTER_TOLERANCE_DP = 1f
        val INDICATOR_SIZE = 28.dp
        val wideButtonModifier = Modifier.width(320.dp).height(50.dp)
        const val LEADING_ICON_DESCRIPTION = "Leading icon"
        val LEADING_ICON_SIZE = 22.dp
        val LEADING_ICON_SPACING = 8.dp
        val DEFAULT_LEADING_ICON_SPACING = 15.dp
        const val SPACING_TOLERANCE_DP = 1f
    }
}
