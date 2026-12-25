package core.videotrim.internal

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberVideoTrimPlatform(): VideoTrimPlatform = UnsupportedVideoTrimPlatform
