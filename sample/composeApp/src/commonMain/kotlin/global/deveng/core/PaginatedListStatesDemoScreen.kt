package global.deveng.core

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import core.presentation.component.CustomButton
import core.presentation.component.PaginatedListView
import core.presentation.pagination.model.PaginatedListState

private val DEMO_ITEMS = (1..20).map { index -> "Item $index" }

@Composable
internal fun PaginatedListStatesDemoScreen(onBack: () -> Unit) {
    var listState by remember { mutableStateOf(PaginatedListState(items = DEMO_ITEMS, hasLoadedBefore = true)) }
    val emptyState = PaginatedListState<String>(hasLoadedBefore = true)
    val errorState = PaginatedListState<String>(isError = true)
    val firstPageLoadingState = PaginatedListState<String>(isInitialLoad = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CustomButton(modifier = Modifier.height(44.dp), text = "Back", onClick = onBack)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomButton(modifier = Modifier.weight(1f).height(44.dp), text = "Loaded", onClick = {
                listState = PaginatedListState(items = DEMO_ITEMS, hasLoadedBefore = true)
            })
            CustomButton(modifier = Modifier.weight(1f).height(44.dp), text = "Empty", onClick = { listState = emptyState })
            CustomButton(modifier = Modifier.weight(1f).height(44.dp), text = "Error", onClick = { listState = errorState })
            CustomButton(modifier = Modifier.weight(1f).height(44.dp), text = "Loading", onClick = {
                listState = firstPageLoadingState
            })
        }

        PaginatedListView(
            modifier = Modifier.weight(1f),
            state = listState,
            onScrollReachNextPageThreshold = {},
            onSwipeAtListsEnd = {},
            itemSlot = { item -> Text(modifier = Modifier.fillMaxWidth(), text = item) },
            emptySlot = {
                DemoStateMessage(message = "No items yet.", actionText = "Load items") {
                    listState = PaginatedListState(items = DEMO_ITEMS, hasLoadedBefore = true)
                }
            },
            firstPageErrorSlot = {
                DemoStateMessage(message = "The items could not be loaded.", actionText = "Retry") {
                    listState = PaginatedListState(items = DEMO_ITEMS, hasLoadedBefore = true)
                }
            },
            firstPageLoadingSlot = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(text = "Loading items…")
                }
            }
        )
    }
}

@Composable
private fun DemoStateMessage(message: String, actionText: String, onActionClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = message)
        CustomButton(modifier = Modifier.height(44.dp), text = actionText, onClick = onActionClick)
    }
}
