package global.deveng.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import com.deveng.calf.io.getSize
import com.deveng.calf.picker.FilePickerFileType
import com.deveng.calf.picker.FilePickerSettings
import com.deveng.calf.picker.ImageRepresentationMode
import com.deveng.calf.picker.rememberFilePickerLauncher
import core.presentation.component.chips.ChipItem
import core.presentation.component.CustomButton
import core.presentation.component.CustomIconButton
import core.presentation.component.videoplayer.InlineVideoPlayer
import core.presentation.theme.CoreRegularTextStyle
import core.videotrim.VideoLocation
import core.videotrim.VideoTrimLimits
import core.videotrim.VideoTrimResult
import core.videotrim.VideoTrimScreen
import core.videotrim.VideoTrimTexts
import core.videotrim.formatVideoTrimDuration
import core.videotrim.formatVideoTrimMegabytes
import deveng_core_kmp.sample.composeapp.generated.resources.Res
import deveng_core_kmp.sample.composeapp.generated.resources.ic_arrow_left
import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime

private val ChipVerticalPadding = 14.dp
private const val BYTES_PER_MEGABYTE = 1_000_000L
private const val MAX_DURATION_SECONDS = 60
private const val MAX_DURATION_MILLIS = MAX_DURATION_SECONDS * 1_000L

private val VideoTrimDemoTexts = VideoTrimTexts(
    title = "Trim video",
    closeButtonDescription = "Close",
    videoDescription = "Video preview",
    playButtonDescription = "Play selection",
    pauseButtonDescription = "Pause",
    startHandleDescription = "Start of the selection",
    endHandleDescription = "End of the selection",
    selectionDuration = { "Selected ${formatVideoTrimDuration(it)}" },
    estimatedSize = { "About ${formatVideoTrimMegabytes(it)} MB" },
    durationLimitExceeded = "Choose $MAX_DURATION_SECONDS seconds or less",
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

private enum class VideoTrimDemoLimits(val title: String, val limits: VideoTrimLimits) {
    SIZE_AND_LENGTH(
        title = "20 MB, 60 seconds",
        limits = VideoTrimLimits(maxSizeBytes = 20 * BYTES_PER_MEGABYTE, maxDurationMillis = MAX_DURATION_MILLIS),
    ),
    SMALL_SIZE(title = "2 MB", limits = VideoTrimLimits(maxSizeBytes = 2 * BYTES_PER_MEGABYTE)),
    NO_LIMIT(title = "No limit", limits = VideoTrimLimits()),
}

@Composable
internal fun VideoTrimDemoScreen(onBack: () -> Unit) {
    var demoLimits by remember { mutableStateOf(VideoTrimDemoLimits.SIZE_AND_LENGTH) }
    var pickedVideoPath by remember { mutableStateOf<String?>(null) }
    var trimmedVideo by remember { mutableStateOf<TrimmedVideo?>(null) }
    var pickedSizeText by remember { mutableStateOf("") }
    val screenModifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surface)
        .windowInsetsPadding(WindowInsets.safeDrawing)

    val pickerLauncher = rememberFilePickerLauncher(
        type = FilePickerFileType.Video,
        settings = FilePickerSettings(
            imageRepresentationMode = ImageRepresentationMode.Current,
            maxFileSizeBytes = demoLimits.limits.maxSizeBytes,
            isFileOverLimitCopied = true,
        ),
        onResult = { files ->
            val file = files.firstOrNull() ?: return@rememberFilePickerLauncher
            pickedSizeText = file.getSize()?.let { "${formatVideoTrimMegabytes(it)} MB" } ?: "unknown size"
            trimmedVideo = null
            pickedVideoPath = file.toPickedVideoPath()
        },
    )

    val videoPath = pickedVideoPath
    if (videoPath != null) {
        VideoTrimScreen(
            sourcePath = videoPath,
            limits = demoLimits.limits,
            texts = VideoTrimDemoTexts,
            onTrimmed = {
                trimmedVideo = it.toTrimmedVideo(pickedSizeText)
                pickedVideoPath = null
            },
            onClose = { pickedVideoPath = null },
            modifier = screenModifier,
        )
        return
    }

    Column(modifier = screenModifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CustomIconButton(icon = Res.drawable.ic_arrow_left, iconDescription = "Back", onClick = onBack)

        Text(text = "Limits of the trimmed video", style = CoreRegularTextStyle(), color = MaterialTheme.colorScheme.onSurface)

        VideoTrimDemoLimits.entries.forEach { entry ->
            ChipItem(
                text = entry.title,
                isSelected = entry == demoLimits,
                verticalPadding = ChipVerticalPadding,
                unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                onClick = { demoLimits = entry },
            )
        }

        CustomButton(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            text = "Pick a video",
            onClick = pickerLauncher::launch,
        )

        trimmedVideo?.let { TrimmedVideoDetails(it) }
    }
}

@Composable
private fun TrimmedVideoDetails(video: TrimmedVideo) {
    video.details.forEach { Text(text = it, style = CoreRegularTextStyle(), color = MaterialTheme.colorScheme.onSurface) }

    // The player fills its bounds, so they need the shape of the picture to show all of it.
    Box(modifier = Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.TopCenter) {
        InlineVideoPlayer(
            videoUrl = video.filePath,
            videoContentDescription = "Trimmed video",
            modifier = Modifier.aspectRatio(video.aspectRatio).clipToBounds(),
        )
    }
}

private class TrimmedVideo(val filePath: String, val aspectRatio: Float, val details: List<String>)

private fun VideoTrimResult.Success.toTrimmedVideo(pickedSizeText: String) = TrimmedVideo(
    filePath = filePath,
    aspectRatio = sourceMetadata.widthPixels.toFloat() / sourceMetadata.heightPixels,
    details = describeResult(this, pickedSizeText),
)

private fun describeResult(result: VideoTrimResult.Success, pickedSizeText: String): List<String> {
    val metadata = result.sourceMetadata

    return listOf(
        "Picked $pickedSizeText, ${formatVideoTrimDuration(metadata.durationMillis)}",
        "Kept ${formatVideoTrimDuration(result.startMillis)} to ${formatVideoTrimDuration(result.endMillis)}",
        "New file: ${formatVideoTrimMegabytes(result.sizeBytes)} MB",
        "Recorded: ${metadata.captureTime?.let(::formatCaptureTime) ?: "not in the file"}",
        "Location: ${metadata.location?.let(::formatLocation) ?: "not in the file"}",
    )
}

private val CaptureTimeFormat = LocalDateTime.Format {
    dayOfMonth(Padding.NONE)
    char(' ')
    monthName(MonthNames.ENGLISH_FULL)
    char(' ')
    year()
    chars(", ")
    hour()
    char(':')
    minute()
}

private fun formatCaptureTime(captureTime: Instant): String =
    captureTime.toLocalDateTime(TimeZone.currentSystemDefault()).format(CaptureTimeFormat)

private fun formatLocation(location: VideoLocation): String {
    val latitudeSide = if (location.latitude < 0) "S" else "N"
    val longitudeSide = if (location.longitude < 0) "W" else "E"

    return "${abs(location.latitude)}° $latitudeSide, ${abs(location.longitude)}° $longitudeSide"
}
