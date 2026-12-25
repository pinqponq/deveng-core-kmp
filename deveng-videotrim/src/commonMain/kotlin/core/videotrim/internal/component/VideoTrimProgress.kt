package core.videotrim.internal.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import core.presentation.component.CustomButton
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme

@Composable
internal fun VideoTrimProgress(
    progress: Float,
    progressPercent: Int,
    texts: VideoTrimTexts,
    theme: VideoTrimTheme,
    onCancelButtonClick: () -> Unit,
) {
    Text(
        text = texts.trimProgress(progressPercent),
        style = theme.messageTextStyle,
        color = theme.contentColor,
    )

    LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth(),
        progress = { progress },
        color = theme.selectionColor,
        trackColor = theme.timelineBackgroundColor,
    )

    CustomButton(
        modifier = Modifier.fillMaxWidth(),
        text = texts.cancelButton,
        onClick = onCancelButtonClick,
    )
}
