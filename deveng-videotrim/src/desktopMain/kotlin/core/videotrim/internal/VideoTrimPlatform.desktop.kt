package core.videotrim.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun rememberVideoTrimPlatform(): VideoTrimPlatform = UnsupportedVideoTrimPlatform

internal actual fun Modifier.excludeFromSystemGestures(): Modifier = this
