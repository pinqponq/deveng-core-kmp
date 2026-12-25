package core.videotrim.internal.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import core.videotrim.VideoTrimTheme

@Composable
internal fun VideoTrimCenteredContent(theme: VideoTrimTheme, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(theme.contentPadding),
        verticalArrangement = Arrangement.spacedBy(theme.contentSpacing, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}
