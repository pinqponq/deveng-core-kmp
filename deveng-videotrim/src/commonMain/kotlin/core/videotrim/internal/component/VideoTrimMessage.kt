package core.videotrim.internal.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import core.presentation.theme.AppTheme
import core.videotrim.VideoTrimDefaults
import core.videotrim.VideoTrimTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun VideoTrimMessage(text: String, theme: VideoTrimTheme) {
    Text(
        text = text,
        style = theme.messageTextStyle,
        color = theme.contentColor,
        textAlign = TextAlign.Center,
    )
}

@Preview
@Composable
private fun VideoTrimMessagePreview() {
    AppTheme {
        val theme = VideoTrimDefaults.theme()
        VideoTrimCenteredContent(theme) { VideoTrimMessage(text = "The video could not be opened", theme = theme) }
    }
}
