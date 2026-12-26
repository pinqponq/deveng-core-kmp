package core.videotrim

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import core.presentation.theme.AppTheme
import core.videotrim.fake.FakeVideoTrimPlatform

internal val TestTexts = VideoTrimTexts(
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

@Composable
internal fun TestVideoTrimScreen(
    platform: FakeVideoTrimPlatform,
    limits: VideoTrimLimits = VideoTrimLimits(),
    isDarkTheme: Boolean = false,
    onTrimmed: (VideoTrimResult.Success) -> Unit = {},
    onClose: () -> Unit = {},
    theme: VideoTrimTheme? = null,
) {
    AppTheme(darkTheme = isDarkTheme) {
        MaterialTheme(colorScheme = if (isDarkTheme) MaterialTheme.colorScheme else lightColorScheme()) {
            VideoTrimScreen(
                platform = platform,
                sourcePath = "/videos/source.mp4",
                limits = limits,
                texts = TestTexts,
                onTrimmed = onTrimmed,
                onClose = onClose,
                modifier = Modifier,
                theme = theme ?: VideoTrimDefaults.theme(),
            )
        }
    }
}
