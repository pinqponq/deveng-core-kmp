package global.deveng.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.presentation.component.CustomButton
import core.presentation.component.CustomHeader
import core.presentation.layout.calculateCenteredContentHorizontalPadding
import core.presentation.layout.centeredContentWidth
import core.presentation.pointer.consumeMouseWheelOverscroll
import core.presentation.pointer.horizontalMouseDrag
import core.presentation.pointer.mouseDraggableHorizontalScroll
import core.presentation.refresh.RefreshRequestsEffect
import core.presentation.theme.CoreMediumTextStyle
import core.presentation.theme.CoreRegularTextStyle
import core.util.grid.AdaptiveGridCells
import core.util.multiplatform.isMousePointerHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STRIP_ITEM_COUNT = 20
private const val PAGE_COUNT = 5
private const val GRID_ITEM_COUNT = 40
private const val GRID_MINIMUM_COLUMN_COUNT = 2
private const val REFRESH_DURATION_MILLIS = 1_000L
private val GRID_CELL_MIN_WIDTH = 150.dp
private val CONTENT_MAX_WIDTH = 600.dp
private val CONTENT_HORIZONTAL_PADDING = 16.dp
private val ITEM_SPACING = 12.dp
private val TILE_COLOR = Color(0xFFE0F2F1)
private val PAGE_COLOR = Color(0xFFD1C4E9)
private val DISABLED_BUTTON_COLOR = Color(0xFFE0E0E0)
private val DISABLED_BUTTON_TEXT_COLOR = Color(0xFF5F5F5F)

/**
 * Playground for the mouse and wide window helpers. In a wide window the content stays centered and the wheel also
 * scrolls beside it. The strip and the pager can be dragged with a mouse, the grid adds columns but never shows fewer
 * than two, and the wheel does not start a refresh at the top while a finger does. In the desktop sample F5, Ctrl+R or
 * Command+R refreshes, and a button shows a file in the file manager.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PointerAndWideWindowDemoScreen(onBack: () -> Unit) {
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshCount by remember { mutableIntStateOf(0) }

    RefreshRequestsEffect(isRefreshing = isRefreshing, onRefresh = { isRefreshing = true })
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) return@LaunchedEffect

        delay(timeMillis = REFRESH_DURATION_MILLIS)
        refreshCount++
        isRefreshing = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(color = Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        CustomHeader(
            modifier = Modifier.centeredContentWidth(
                contentMaxWidth = CONTENT_MAX_WIDTH,
                contentHorizontalPadding = CONTENT_HORIZONTAL_PADDING,
            ),
            containerPadding = PaddingValues(horizontal = CONTENT_HORIZONTAL_PADDING, vertical = 12.dp),
            backgroundColor = Color.White,
            leftIconDescription = "Back",
            onLeftIconClick = onBack,
            centerSlot = {
                Text(text = "Refreshed $refreshCount times", style = CoreMediumTextStyle().copy(fontSize = 18.sp))
            },
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxSize(),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().consumeMouseWheelOverscroll()) {
                val horizontalPadding = calculateCenteredContentHorizontalPadding(
                    availableWidth = maxWidth,
                    minimumPadding = CONTENT_HORIZONTAL_PADDING,
                    contentMaxWidth = CONTENT_MAX_WIDTH,
                )

                LazyVerticalGrid(
                    columns = AdaptiveGridCells(
                        minimumColumnCount = GRID_MINIMUM_COLUMN_COUNT,
                        cellMinWidth = GRID_CELL_MIN_WIDTH,
                    ),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(space = ITEM_SPACING),
                    horizontalArrangement = Arrangement.spacedBy(space = ITEM_SPACING),
                ) {
                    item(span = { GridItemSpan(currentLineSpan = maxLineSpan) }) { DraggableStrip() }

                    item(span = { GridItemSpan(currentLineSpan = maxLineSpan) }) { DraggablePager() }

                    revealSampleFile?.let { onRevealFile ->
                        item(span = { GridItemSpan(currentLineSpan = maxLineSpan) }) {
                            CustomButton(
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                text = "Show a file in the file manager",
                                onClick = { onRevealFile() },
                            )
                        }
                    }

                    items(count = GRID_ITEM_COUNT) { index ->
                        DemoTile(text = "Cell ${index + 1}", color = TILE_COLOR, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableStrip() {
    DemoSection(title = "Drag this row with the mouse") {
        Row(
            modifier = Modifier.mouseDraggableHorizontalScroll(),
            horizontalArrangement = Arrangement.spacedBy(space = ITEM_SPACING),
        ) {
            repeat(times = STRIP_ITEM_COUNT) { index ->
                DemoTile(text = "Item ${index + 1}", color = TILE_COLOR, modifier = Modifier.width(120.dp))
            }
        }
    }
}

@Composable
private fun DraggablePager() {
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val coroutineScope = rememberCoroutineScope()

    DemoSection(title = "Drag these pages with the mouse") {
        HorizontalPager(
            state = pagerState,
            pageSpacing = ITEM_SPACING,
            modifier = Modifier.horizontalMouseDrag(
                scrollableState = pagerState,
                flingBehavior = PagerDefaults.flingBehavior(state = pagerState),
            ),
        ) { page ->
            DemoTile(text = "Page ${page + 1} of $PAGE_COUNT", color = PAGE_COLOR, modifier = Modifier.fillMaxWidth())
        }

        if (samplePlatform.isMousePointerHost()) {
            Row(horizontalArrangement = Arrangement.spacedBy(space = ITEM_SPACING)) {
                CustomButton(
                    modifier = Modifier.width(140.dp).height(48.dp),
                    text = "Previous",
                    enabled = pagerState.canScrollBackward,
                    disabledContainerColor = DISABLED_BUTTON_COLOR,
                    disabledContentColor = DISABLED_BUTTON_TEXT_COLOR,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                )

                CustomButton(
                    modifier = Modifier.width(140.dp).height(48.dp),
                    text = "Next",
                    enabled = pagerState.canScrollForward,
                    disabledContainerColor = DISABLED_BUTTON_COLOR,
                    disabledContentColor = DISABLED_BUTTON_TEXT_COLOR,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                )
            }
        }
    }
}

@Composable
private fun DemoSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(space = 8.dp)) {
        Text(text = title, style = CoreMediumTextStyle().copy(fontSize = 16.sp))

        content()
    }
}

@Composable
private fun DemoTile(text: String, color: Color, modifier: Modifier) {
    Box(
        modifier = modifier
            .height(80.dp)
            .background(color = color, shape = RoundedCornerShape(size = 12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = CoreRegularTextStyle().copy(fontSize = 16.sp))
    }
}
