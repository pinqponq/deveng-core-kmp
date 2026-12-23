package core.presentation.component.mediaviewer.internal

internal data class VideoControlBarUiState(
    val isPauseIconVisible: Boolean,
    val isMutedIconVisible: Boolean,
    val isSeekEnabled: Boolean,
    val playedFraction: Float,
    val positionText: String,
    val durationText: String,
)
