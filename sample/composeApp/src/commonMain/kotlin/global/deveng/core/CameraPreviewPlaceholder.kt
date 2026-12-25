package global.deveng.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import core.presentation.motion.shimmer

private val PlaceholderBaseColor = Color(0xFF262626)
private val PlaceholderHighlightColor = Color(0xFF3A3A3A)

@Composable
internal fun CameraPreviewPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .shimmer(baseColor = PlaceholderBaseColor, highlightColor = PlaceholderHighlightColor),
    )
}
