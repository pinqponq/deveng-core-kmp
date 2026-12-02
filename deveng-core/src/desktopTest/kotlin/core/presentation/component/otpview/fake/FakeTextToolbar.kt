package core.presentation.component.otpview.fake

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus

class FakeTextToolbar : TextToolbar {
    var onPaste: (() -> Unit)? = null
    var menuRect: Rect = Rect.Zero

    override val status: TextToolbarStatus
        get() = if (onPaste == null) TextToolbarStatus.Hidden else TextToolbarStatus.Shown

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        menuRect = rect
        onPaste = onPasteRequested
    }

    override fun hide() {
        onPaste = null
    }
}
