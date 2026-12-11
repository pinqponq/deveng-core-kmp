package core.presentation.component.paginatedlistview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import core.presentation.component.PaginatedListView
import core.presentation.pagination.model.PaginatedListState
import core.presentation.theme.AppTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PaginatedListViewFirstPageLoadingSlotTest {

    @Test
    fun setContent_whileTheFirstPageLoadsWithALoadingSlot_showsTheSlotInPlaceOfTheSpinner() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(isInitialLoad = true), isReverseLayout = false, isSlotGiven = true) }

        onNodeWithText(LOADING_SLOT_TEXT).assertExists()
        onAllNodes(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertCountEquals(0)
    }

    @Test
    fun setContent_whileTheFirstPageLoadsWithoutALoadingSlot_showsThePlainSpinner() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(isInitialLoad = true), isReverseLayout = false, isSlotGiven = false) }

        onAllNodes(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertCountEquals(1)
        onNodeWithText(LOADING_SLOT_TEXT).assertDoesNotExist()
    }

    @Test
    fun setContent_whileTheFirstPageLoadsInAReverseList_centersTheSlotInTheListHeight() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(isInitialLoad = true), isReverseLayout = true, isSlotGiven = true) }

        val slotBounds = onNodeWithText(LOADING_SLOT_TEXT).getBoundsInRoot()
        val slotCenter = (slotBounds.top + slotBounds.bottom) / 2
        val listCenter = LIST_HEIGHT / 2

        assertTrue(abs((slotCenter - listCenter).value) <= CENTER_TOLERANCE, "slot centre was $slotCenter")
    }

    @Test
    fun setContent_whileTheFirstPageLoadsInANormalList_centersTheSlotInTheListHeight() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(isInitialLoad = true), isReverseLayout = false, isSlotGiven = true) }

        val slotBounds = onNodeWithText(LOADING_SLOT_TEXT).getBoundsInRoot()
        val slotCenter = (slotBounds.top + slotBounds.bottom) / 2
        val listCenter = LIST_HEIGHT / 2

        assertTrue(abs((slotCenter - listCenter).value) <= CENTER_TOLERANCE, "slot centre was $slotCenter")
    }

    @Test
    fun setContent_whileTheFirstPageLoadsWithALoadingSlot_drawsOnlyTheSlotItem() = runDesktopComposeUiTest {
        val listState = LazyListState()
        setContent {
            ListView(state = PaginatedListState(isInitialLoad = true), isReverseLayout = false, isSlotGiven = true, listState = listState)
        }

        waitForIdle()
        assertEquals(1, listState.layoutInfo.totalItemsCount)
    }

    @Test
    fun setContent_whileTheFirstPageLoadsWithoutALoadingSlot_drawsTheSpinnerAndTheBottomSpacer() = runDesktopComposeUiTest {
        val listState = LazyListState()
        setContent {
            ListView(state = PaginatedListState(isInitialLoad = true), isReverseLayout = false, isSlotGiven = false, listState = listState)
        }

        waitForIdle()
        assertEquals(2, listState.layoutInfo.totalItemsCount)
    }

    @Test
    fun setContent_whileALaterPageLoadsWithALoadingSlot_showsTheItemsAndThePlainSpinner() = runDesktopComposeUiTest {
        setContent {
            ListView(
                state = PaginatedListState(items = listOf(ITEM), hasLoadedBefore = true, hasNextPage = true, isNextPageLoading = true),
                isReverseLayout = false,
                isSlotGiven = true
            )
        }

        onNodeWithText(ITEM).assertExists()
        onNodeWithText(LOADING_SLOT_TEXT).assertDoesNotExist()
        onAllNodes(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertCountEquals(1)
    }

    @Composable
    private fun ListView(
        state: PaginatedListState<String>,
        isReverseLayout: Boolean,
        isSlotGiven: Boolean,
        listState: LazyListState = LazyListState()
    ) {
        AppTheme(darkTheme = false) {
            Box(modifier = Modifier.size(width = LIST_WIDTH, height = LIST_HEIGHT)) {
                PaginatedListView(
                    state = state,
                    listState = listState,
                    onScrollReachNextPageThreshold = {},
                    onSwipeAtListsEnd = {},
                    itemSlot = { item -> Text(text = item) },
                    isReverseLayout = isReverseLayout,
                    firstPageLoadingSlot = if (isSlotGiven) {
                        { Text(text = LOADING_SLOT_TEXT) }
                    } else {
                        null
                    }
                )
            }
        }
    }

    private companion object {
        const val LOADING_SLOT_TEXT = "Loading items"
        const val ITEM = "Item"
        const val CENTER_TOLERANCE = 1f
        val LIST_WIDTH = 300.dp
        val LIST_HEIGHT = 400.dp
    }
}
