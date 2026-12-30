package core.presentation.refresh

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** Whether this is the key press that reloads a page in browsers: F5, Ctrl+R or Command+R. */
fun KeyEvent.isRefreshShortcut(): Boolean {
    if (type != KeyEventType.KeyDown) return false

    return key == Key.F5 || (key == Key.R && (isMetaPressed || isCtrlPressed))
}
