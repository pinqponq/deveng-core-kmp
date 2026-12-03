package core.presentation.component.paginatedlistview

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import core.presentation.component.PaginatedListView
import core.presentation.pagination.model.PaginatedListState
import core.presentation.theme.AppTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class PaginatedListViewStateSlotTest {

    @Test
    fun setContent_withAnEmptyLoadedListAndAnEmptySlot_showsTheSlotInPlaceOfTheText() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(hasLoadedBefore = true), isSlotGiven = true) }

        onNodeWithText(EMPTY_SLOT_TEXT).assertExists()
        onNodeWithText(EMPTY_TEXT).assertDoesNotExist()
    }

    @Test
    fun setContent_withAnEmptyLoadedListWithoutSlots_showsTheEmptyText() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(hasLoadedBefore = true), isSlotGiven = false) }

        onNodeWithText(EMPTY_TEXT).assertExists()
    }

    @Test
    fun setContent_withAFirstPageErrorAndAnErrorSlot_showsTheSlotInPlaceOfTheTexts() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(isError = true), isSlotGiven = true) }

        onNodeWithText(ERROR_SLOT_TEXT).assertExists()
        onNodeWithText(ERROR_TEXT).assertDoesNotExist()
        onNodeWithText(EMPTY_SLOT_TEXT).assertDoesNotExist()
    }

    @Test
    fun setContent_withAFirstPageErrorWithoutSlots_showsTheErrorText() = runDesktopComposeUiTest {
        setContent { ListView(state = PaginatedListState(isError = true), isSlotGiven = false) }

        onNodeWithText(ERROR_TEXT).assertExists()
    }

    @Test
    fun setContent_withALaterPageError_showsTheErrorTextUnderTheItemsEvenWithAnErrorSlot() = runDesktopComposeUiTest {
        setContent {
            ListView(state = PaginatedListState(items = listOf(ITEM), hasLoadedBefore = true, hasNextPage = true, isError = true), isSlotGiven = true)
        }

        onNodeWithText(ITEM).assertExists()
        onNodeWithText(ERROR_TEXT).assertExists()
        onNodeWithText(ERROR_SLOT_TEXT).assertDoesNotExist()
    }

    @Composable
    private fun ListView(state: PaginatedListState<String>, isSlotGiven: Boolean) {
        AppTheme(darkTheme = false) {
            PaginatedListView(
                state = state,
                onScrollReachNextPageThreshold = {},
                onSwipeAtListsEnd = {},
                itemSlot = { item -> Text(text = item) },
                emptyListText = EMPTY_TEXT,
                errorText = ERROR_TEXT,
                emptySlot = if (isSlotGiven) {
                    { Text(text = EMPTY_SLOT_TEXT) }
                } else {
                    null
                },
                firstPageErrorSlot = if (isSlotGiven) {
                    { Text(text = ERROR_SLOT_TEXT) }
                } else {
                    null
                }
            )
        }
    }

    private companion object {
        const val ITEM = "First item"
        const val EMPTY_TEXT = "Nothing here"
        const val EMPTY_SLOT_TEXT = "Nothing here yet, add one"
        const val ERROR_TEXT = "Could not load"
        const val ERROR_SLOT_TEXT = "Could not load, try again"
    }
}
