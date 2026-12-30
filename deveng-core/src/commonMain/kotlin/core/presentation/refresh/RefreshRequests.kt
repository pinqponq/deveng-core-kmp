package core.presentation.refresh

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Emits when the user asks for a refresh without a pull, for example with a keyboard shortcut in a desktop window.
 * The window provides the flow and [RefreshRequestsEffect] listens to it. Without a provider it never emits.
 */
val LocalRefreshRequests = staticCompositionLocalOf<Flow<Unit>> { emptyFlow() }

/**
 * Refreshes the screen for every request of [LocalRefreshRequests]. A request that arrives while a refresh is running
 * is dropped.
 *
 * @param isRefreshing Whether a refresh is running now.
 * @param onRefresh Starts the refresh, the same callback the screen's pull-to-refresh container gets.
 */
@Composable
fun RefreshRequestsEffect(isRefreshing: Boolean, onRefresh: () -> Unit) {
    val refreshRequests = LocalRefreshRequests.current
    val currentIsRefreshing by rememberUpdatedState(newValue = isRefreshing)
    val currentOnRefresh by rememberUpdatedState(newValue = onRefresh)
    LaunchedEffect(refreshRequests) {
        refreshRequests.collect {
            if (!currentIsRefreshing) currentOnRefresh()
        }
    }
}
