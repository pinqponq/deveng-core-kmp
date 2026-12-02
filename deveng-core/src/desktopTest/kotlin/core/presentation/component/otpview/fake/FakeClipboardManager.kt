@file:Suppress("DEPRECATION")

package core.presentation.component.otpview.fake

import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.AnnotatedString

class FakeClipboardManager : ClipboardManager {
    var content: AnnotatedString? = null

    override fun getText(): AnnotatedString? = content

    override fun setText(annotatedString: AnnotatedString) {
        content = annotatedString
    }
}
