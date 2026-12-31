package core.videotrim.internal.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import core.presentation.component.CustomButton
import core.presentation.component.progressindicatorbars.ProgressIndicatorBars
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme

@Composable
internal fun VideoTrimProgress(
    progress: Float,
    progressPercent: Int,
    isRetry: Boolean,
    texts: VideoTrimTexts,
    theme: VideoTrimTheme,
    onCancelButtonClick: () -> Unit,
) {
    Text(
        text = if (isRetry) texts.trimRetryProgress(progressPercent) else texts.trimProgress(progressPercent),
        style = theme.messageTextStyle,
        color = theme.contentColor,
    )

    ProgressIndicatorBars(
        modifier = Modifier.progressSemantics(progress),
        pageCount = 1,
        currentPage = 0,
        filledIndicatorColor = theme.selectionColor,
        defaultIndicatorColor = theme.timelineBackgroundColor,
        currentPageProgress = progress,
    )

    CustomButton(
        modifier = Modifier.fillMaxWidth().heightIn(min = MinimumTouchHeight),
        text = texts.cancelButton,
        onClick = onCancelButtonClick,
    )
}
