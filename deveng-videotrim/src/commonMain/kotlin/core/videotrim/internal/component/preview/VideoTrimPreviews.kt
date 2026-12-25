package core.videotrim.internal.component.preview

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import core.presentation.theme.AppTheme
import core.videotrim.VideoTrimDefaults
import core.videotrim.VideoTrimTheme
import core.videotrim.internal.component.VideoTrimCenteredContent
import core.videotrim.internal.component.VideoTrimMessage
import org.jetbrains.compose.ui.tooling.preview.Preview

@Preview
@Composable
private fun VideoTrimLoadingPreview() = PreviewContent { theme -> CircularProgressIndicator(color = theme.selectionColor) }

@Preview
@Composable
private fun VideoTrimLoadFailedPreview() =
    PreviewContent { theme -> VideoTrimMessage(text = "The video could not be opened", theme = theme) }

@Preview
@Composable
private fun VideoTrimUnsupportedPreview() =
    PreviewContent { theme -> VideoTrimMessage(text = "Trimming works on Android and iOS", theme = theme) }

@Composable
private fun PreviewContent(content: @Composable (theme: VideoTrimTheme) -> Unit) = AppTheme {
    val theme = VideoTrimDefaults.theme()
    VideoTrimCenteredContent(theme) { content(theme) }
}
