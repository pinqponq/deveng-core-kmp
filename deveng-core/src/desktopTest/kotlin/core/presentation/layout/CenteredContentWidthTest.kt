package core.presentation.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CenteredContentWidthTest {

    @Test
    fun centeredContentWidth_inWideColumn_centersTheContent() = assertContentBounds(
        windowWidth = WIDE_WINDOW_WIDTH,
        expectedLeft = (WIDE_WINDOW_WIDTH.dp - CONTENT_MAX_WIDTH) / 2,
        expectedWidth = CONTENT_MAX_WIDTH
    ) { Column(modifier = Modifier.fillMaxSize()) { CenteredBox() } }

    @Test
    fun centeredContentWidth_inWideLazyColumn_centersTheItem() = assertContentBounds(
        windowWidth = WIDE_WINDOW_WIDTH,
        expectedLeft = (WIDE_WINDOW_WIDTH.dp - CONTENT_MAX_WIDTH) / 2,
        expectedWidth = CONTENT_MAX_WIDTH
    ) { LazyColumn(modifier = Modifier.fillMaxSize()) { item { CenteredBox() } } }

    @Test
    fun centeredContentWidth_withContentPadding_leavesTheFullLimitForTheContent() = assertContentBounds(
        windowWidth = WIDE_WINDOW_WIDTH,
        expectedLeft = (WIDE_WINDOW_WIDTH.dp - CONTENT_MAX_WIDTH) / 2,
        expectedWidth = CONTENT_MAX_WIDTH
    ) { CenteredBox(contentHorizontalPadding = 24.dp) }

    @Test
    fun centeredContentWidth_inPhoneColumn_fillsTheWidth() = assertContentBounds(
        windowWidth = PHONE_WINDOW_WIDTH,
        expectedLeft = 0.dp,
        expectedWidth = PHONE_WINDOW_WIDTH.dp
    ) { Column(modifier = Modifier.fillMaxSize()) { CenteredBox() } }

    @Composable
    private fun CenteredBox(contentHorizontalPadding: Dp = 0.dp) {
        Box(
            modifier = Modifier
                .centeredContentWidth(
                    contentMaxWidth = CONTENT_MAX_WIDTH,
                    contentHorizontalPadding = contentHorizontalPadding
                )
                .padding(horizontal = contentHorizontalPadding)
        ) {
            Box(modifier = Modifier.testTag(tag = CONTENT_TAG).fillMaxWidth().height(height = 10.dp))
        }
    }

    private fun assertContentBounds(
        windowWidth: Int,
        expectedLeft: Dp,
        expectedWidth: Dp,
        content: @Composable () -> Unit
    ) = runDesktopComposeUiTest(width = windowWidth, height = WINDOW_HEIGHT) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f), content = content)
        }

        val bounds = onNodeWithTag(testTag = CONTENT_TAG).getUnclippedBoundsInRoot()
        assertEquals(expected = expectedLeft, actual = bounds.left)
        assertEquals(expected = expectedWidth, actual = bounds.width)
    }

    private companion object {
        const val CONTENT_TAG = "content"
        const val PHONE_WINDOW_WIDTH = 400
        const val WIDE_WINDOW_WIDTH = 1280
        const val WINDOW_HEIGHT = 800
        val CONTENT_MAX_WIDTH = 500.dp
    }
}
