package core.presentation.refresh

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(InternalComposeUiApi::class)
class RefreshShortcutTest {

    @Test
    fun checkShortcut_withF5_isRefresh() =
        assertTrue(actual = KeyEvent(key = Key.F5, type = KeyEventType.KeyDown).isRefreshShortcut())

    @Test
    fun checkShortcut_withCommandR_isRefresh() =
        assertTrue(actual = KeyEvent(key = Key.R, type = KeyEventType.KeyDown, isMetaPressed = true).isRefreshShortcut())

    @Test
    fun checkShortcut_withControlR_isRefresh() =
        assertTrue(actual = KeyEvent(key = Key.R, type = KeyEventType.KeyDown, isCtrlPressed = true).isRefreshShortcut())

    @Test
    fun checkShortcut_withPlainR_isNotRefresh() =
        assertFalse(actual = KeyEvent(key = Key.R, type = KeyEventType.KeyDown).isRefreshShortcut())

    @Test
    fun checkShortcut_whenTheKeyIsReleased_isNotRefresh() =
        assertFalse(actual = KeyEvent(key = Key.F5, type = KeyEventType.KeyUp).isRefreshShortcut())
}
