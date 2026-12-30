package core.presentation.layout

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class CenteredContentHorizontalPaddingTest {

    @Test
    fun calculatePadding_inPhoneWindow_returnsMinimumPadding() {
        assertEquals(expected = MINIMUM_PADDING, actual = calculatePadding(availableWidth = 360.dp))
    }

    @Test
    fun calculatePadding_whenMinimumPaddingJustFits_returnsMinimumPadding() {
        val padding = calculatePadding(availableWidth = CONTENT_MAX_WIDTH + MINIMUM_PADDING * 2)

        assertEquals(expected = MINIMUM_PADDING, actual = padding)
    }

    @Test
    fun calculatePadding_inWideWindow_leavesContentMaxWidthForTheContent() {
        val padding = calculatePadding(availableWidth = WIDE_WINDOW_WIDTH)

        assertEquals(expected = CONTENT_MAX_WIDTH, actual = WIDE_WINDOW_WIDTH - padding * 2)
    }

    private fun calculatePadding(availableWidth: Dp): Dp = calculateCenteredContentHorizontalPadding(
        availableWidth = availableWidth,
        minimumPadding = MINIMUM_PADDING,
        contentMaxWidth = CONTENT_MAX_WIDTH
    )

    private companion object {
        val CONTENT_MAX_WIDTH = 500.dp
        val MINIMUM_PADDING = 24.dp
        val WIDE_WINDOW_WIDTH = 1280.dp
    }
}
