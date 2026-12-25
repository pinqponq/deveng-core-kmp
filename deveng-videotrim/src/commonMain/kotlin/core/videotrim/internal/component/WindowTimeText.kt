package core.videotrim.internal.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import core.videotrim.VideoTrimTheme

@Composable
internal fun WindowTimeText(text: String, theme: VideoTrimTheme) {
    Text(
        text = text,
        style = theme.timelineTimeTextStyle,
        color = theme.secondaryContentColor,
    )
}
