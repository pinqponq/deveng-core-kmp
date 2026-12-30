import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import core.presentation.refresh.LocalRefreshRequests
import core.presentation.refresh.isRefreshShortcut
import java.awt.Dimension
import global.deveng.core.App
import kotlinx.coroutines.flow.MutableSharedFlow

fun main() = application {
    val refreshRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    Window(
        title = "deveng-core-kmp",
        state = rememberWindowState(width = 800.dp, height = 600.dp),
        onCloseRequest = ::exitApplication,
        onKeyEvent = { keyEvent -> keyEvent.isRefreshShortcut() && refreshRequests.tryEmit(value = Unit) },
    ) {
        window.minimumSize = Dimension(350, 600)
        CompositionLocalProvider(LocalRefreshRequests provides refreshRequests) {
            App()
        }
    }
}
