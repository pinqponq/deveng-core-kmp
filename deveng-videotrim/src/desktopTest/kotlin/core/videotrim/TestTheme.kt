package core.videotrim

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Every color occurs once, so a pixel tells which part of the screen drew it. */
internal val TestTheme = VideoTrimTheme(
    backgroundColor = Color(0xFF101010),
    contentColor = Color(0xFF00FF01),
    secondaryContentColor = Color(0xFF02FF80),
    errorColor = Color(0xFFFF0003),
    videoBackgroundColor = Color(0xFF404004),
    timelineBackgroundColor = Color(0xFF800005),
    unselectedPartColor = Color(0xFF000680),
    selectionColor = Color(0xFFFFFF07),
    selectionGripColor = Color(0xFF08FFFF),
    playheadColor = Color(0xFFFF09FF),
    playButtonBackgroundColor = Color(0xFF0A4080),
    playButtonIconColor = Color(0xFFFFFF0B).copy(red = 0.5f),
    titleTextStyle = TextStyle(fontSize = 30.sp),
    messageTextStyle = TextStyle(fontSize = 30.sp),
    selectionDurationTextStyle = TextStyle(fontSize = 30.sp),
    estimatedSizeTextStyle = TextStyle(fontSize = 30.sp),
    errorTextStyle = TextStyle(fontSize = 30.sp),
    timelineTimeTextStyle = TextStyle(fontSize = 30.sp),
    timelineHeight = 40.dp,
    timelineCornerRadius = 8.dp,
    handleWidth = 20.dp,
    selectionBorderWidth = 4.dp,
    playheadWidth = 4.dp,
)
