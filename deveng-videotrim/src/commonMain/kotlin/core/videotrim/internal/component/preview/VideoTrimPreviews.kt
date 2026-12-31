package core.videotrim.internal.component.preview

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import core.presentation.theme.AppTheme
import core.videotrim.VideoTrimDefaults
import core.videotrim.VideoTrimLimits
import core.videotrim.VideoTrimScreen
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme
import core.videotrim.formatVideoTrimDuration
import core.videotrim.formatVideoTrimMegabytes
import core.videotrim.internal.component.VideoTrimCenteredContent
import core.videotrim.internal.component.VideoTrimMessage
import core.videotrim.internal.component.VideoTrimProgress
import org.jetbrains.compose.ui.tooling.preview.Preview

private val PreviewTexts = VideoTrimTexts(
    title = "Trim video",
    closeButtonDescription = "Close",
    videoDescription = "Video preview",
    playButtonDescription = "Play selection",
    pauseButtonDescription = "Pause",
    startHandleDescription = "Start of the selection",
    endHandleDescription = "End of the selection",
    selectionDuration = { "Selected ${formatVideoTrimDuration(it)}" },
    estimatedSize = { "About ${formatVideoTrimMegabytes(it)} MB" },
    durationLimitExceeded = "Choose 60 seconds or less",
    sizeLimitExceeded = "This part is too large, choose a shorter one",
    confirmButton = "Use this part",
    trimProgress = { "Preparing the video, $it%" },
    trimRetryProgress = { "Too large, making it smaller, $it%" },
    cancelButton = "Cancel",
    trimFailed = "The video could not be trimmed",
    loadFailed = "The video could not be opened",
    retryButton = "Try again",
    unsupported = "Trimming works on Android and iOS",
)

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

@Preview
@Composable
private fun VideoTrimProgressPreview() = PreviewContent { theme ->
    VideoTrimProgress(
        progress = 0.4f,
        progressPercent = 40,
        isRetry = false,
        texts = PreviewTexts,
        theme = theme,
        onCancelButtonClick = {},
    )
}

@Preview
@Composable
private fun VideoTrimEditingPreview() = AppTheme {
    VideoTrimScreen(
        platform = PreviewVideoTrimPlatform,
        sourcePath = "",
        limits = VideoTrimLimits(maxDurationMillis = 60_000),
        texts = PreviewTexts,
        onTrimmed = {},
        onClose = {},
        modifier = Modifier,
        theme = VideoTrimDefaults.theme(),
    )
}

@Composable
private fun PreviewContent(content: @Composable (theme: VideoTrimTheme) -> Unit) = AppTheme {
    val theme = VideoTrimDefaults.theme()
    VideoTrimCenteredContent(theme) { content(theme) }
}
