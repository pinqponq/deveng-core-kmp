package core.presentation.component.otpview.fake

import androidx.compose.ui.platform.SoftwareKeyboardController

class FakeSoftwareKeyboardController : SoftwareKeyboardController {
    var hideCount = 0
        private set

    override fun show() = Unit

    override fun hide() {
        hideCount++
    }
}
