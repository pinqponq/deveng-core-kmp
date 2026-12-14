package core.presentation.component.paginatedlistview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import core.presentation.component.PaginatedListView
import core.presentation.pagination.model.PaginatedListState
import core.presentation.theme.AppTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class PaginatedListViewFirstPageLoadingScreenshotTest {

    @Test
    fun paginatedListView_whileTheFirstPageLoadsWithASlot_matchesBaseline() =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            captureList(name = "paginated_list_first_page_loading_slot", isReverseLayout = false)
        }

    @Test
    fun paginatedListView_whileTheFirstPageLoadsWithASlotInAReverseList_matchesBaseline() =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            captureList(name = "paginated_list_first_page_loading_slot_reverse", isReverseLayout = true)
        }

    private fun ComposeUiTest.captureList(name: String, isReverseLayout: Boolean) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = SCREENSHOT_DENSITY)) {
                AppTheme(darkTheme = false) {
                    PaginatedListView(
                        modifier = Modifier.fillMaxSize(),
                        state = PaginatedListState<String>(isInitialLoad = true),
                        onScrollReachNextPageThreshold = {},
                        onSwipeAtListsEnd = {},
                        itemSlot = { item -> Text(text = item) },
                        isReverseLayout = isReverseLayout,
                        firstPageLoadingSlot = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(text = LOADING_TEXT)
                            }
                        }
                    )
                }
            }
        }
        mainClock.advanceTimeBy(PROGRESS_ANIMATION_MILLIS)

        onRoot().captureRoboImage(filePath = screenshotPath(name = name))
    }

    private companion object {
        const val CANVAS_WIDTH_PX = 480
        const val CANVAS_HEIGHT_PX = 640
        const val PROGRESS_ANIMATION_MILLIS = 400L
        const val LOADING_TEXT = "Loading items…"
    }
}
