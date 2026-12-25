package core.videotrim.internal.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import core.presentation.component.CustomButton
import core.presentation.theme.CoreMediumTextStyle
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme

private const val PERCENT = 100
private val ProgressTextSize = 16.sp

@Composable
internal fun VideoTrimProgress(
    progress: Float,
    texts: VideoTrimTexts,
    theme: VideoTrimTheme,
    onCancelButtonClick: () -> Unit,
) {
    Text(
        text = texts.trimProgress((progress * PERCENT).toInt()),
        style = CoreMediumTextStyle().copy(fontSize = ProgressTextSize),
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
