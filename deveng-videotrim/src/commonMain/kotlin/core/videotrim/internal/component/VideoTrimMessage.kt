package core.videotrim.internal.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import core.videotrim.VideoTrimTheme

@Composable
internal fun VideoTrimMessage(text: String, theme: VideoTrimTheme) {
    Text(
        text = text,
        style = theme.messageTextStyle,
        color = theme.contentColor,
        textAlign = TextAlign.Center,
    )
}
