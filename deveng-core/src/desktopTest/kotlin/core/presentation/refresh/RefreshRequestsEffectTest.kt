package core.presentation.refresh

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RefreshRequestsEffectTest {

    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var isRefreshing by mutableStateOf(value = false)
    private var refreshCount = 0

    @Test
    fun requestRefresh_whenIdle_refreshesOnce() = runComposeUiTest {
        setEffect()

        requestRefresh()

        assertEquals(expected = 1, actual = refreshCount)
    }

    @Test
    fun requestRefresh_whileRefreshing_isDropped() = runComposeUiTest {
        isRefreshing = true
        setEffect()

        requestRefresh()
        isRefreshing = false
        waitForIdle()

        assertEquals(expected = 0, actual = refreshCount)
    }

    @Test
    fun requestRefresh_afterTheRefreshEnded_refreshesAgain() = runComposeUiTest {
        isRefreshing = true
        setEffect()
        isRefreshing = false
        waitForIdle()

        requestRefresh()

        assertEquals(expected = 1, actual = refreshCount)
    }

    private fun ComposeUiTest.requestRefresh() {
        refreshRequests.tryEmit(value = Unit)
        waitForIdle()
    }

    private fun ComposeUiTest.setEffect() {
        setContent {
            CompositionLocalProvider(LocalRefreshRequests provides refreshRequests) {
                RefreshRequestsEffect(isRefreshing = isRefreshing, onRefresh = { refreshCount++ })
            }
        }
        waitForIdle()
    }
}
