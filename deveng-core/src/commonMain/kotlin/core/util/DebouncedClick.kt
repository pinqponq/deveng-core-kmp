package core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A click handler that calls [onClick] and then ignores further clicks for [debounceMillis].
 */
@Composable
internal fun rememberDebouncedClick(debounceMillis: Long, onClick: () -> Unit): () -> Unit {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentDebounceMillis by rememberUpdatedState(debounceMillis)
    val coroutineScope = rememberCoroutineScope()
    var isClickAccepted by remember { mutableStateOf(true) }

    return remember {
        {
            if (isClickAccepted) {
                isClickAccepted = false
                currentOnClick()
                coroutineScope.launch {
                    delay(currentDebounceMillis)
                    isClickAccepted = true
                }
            }
        }
    }
}
