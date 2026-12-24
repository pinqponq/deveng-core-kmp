package global.deveng.core

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.domain.camera.compose.CameraFramePreview
import core.domain.camera.compose.rememberCameraKState
import core.domain.camera.enums.CameraLens
import core.domain.camera.state.CameraConfiguration
import core.domain.camera.state.CameraKEvent
import core.domain.camera.state.CameraKState
import core.domain.camera.state.CameraKStateHolder
import core.domain.camera.video.VideoCaptureResult
import core.domain.camera.video.VideoConfiguration
import core.presentation.component.CustomButton
import core.presentation.component.CustomIconButton
import core.presentation.component.videoplayer.InlineVideoPlayer
import core.presentation.theme.CoreMediumTextStyle
import deveng_core_kmp.sample.composeapp.generated.resources.Res
import deveng_core_kmp.sample.composeapp.generated.resources.ic_arrow_left

private const val INLINE_VIDEO_DEMO_URL = "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"
private const val INLINE_VIDEO_DEMO_COUNT = 6
private const val FRAMED_RECORDING_DEMO_MILLIS = 4_000L

/**
 * `InlineVideoPlayer` in a scrolling list (a tap turns the sound of one video on), and `CameraFramePreview` with the
 * middle square marked. The recording of the camera part plays in the same player.
 */
@Composable
internal fun InlineVideoDemoScreen(onBack: () -> Unit) {
    var isCameraVisible by remember { mutableStateOf(false) }
    var recordingUrl by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxSize().background(Color.White).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CustomIconButton(icon = Res.drawable.ic_arrow_left, iconDescription = "Back", onClick = onBack)
            Text(text = "Inline video and framed camera", style = CoreMediumTextStyle().copy(fontSize = 16.sp))
        }
        if (isCameraVisible) {
            FramedCameraDemo(onRecorded = { url ->
                recordingUrl = url
                isCameraVisible = false
            })
        } else {
            CustomButton(
                modifier = Modifier.padding(horizontal = 16.dp),
                text = "Record 4 seconds",
                onClick = { isCameraVisible = true },
            )
            InlineVideoList(videoUrlList = listOfNotNull(recordingUrl) + List(INLINE_VIDEO_DEMO_COUNT) { INLINE_VIDEO_DEMO_URL })
        }
    }
}

@Composable
private fun InlineVideoList(videoUrlList: List<String>) {
    var unmutedIndex by remember { mutableStateOf<Int?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(videoUrlList.size) { index ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                InlineVideoPlayer(
                    videoUrl = videoUrlList[index],
                    videoContentDescription = "Video ${index + 1}",
                    modifier = Modifier
                        .size(180.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { unmutedIndex = index.takeIf { it != unmutedIndex } },
                    isMuted = unmutedIndex != index,
                )
                Text(text = if (unmutedIndex == index) "Sound on" else "Muted, tap for sound")
            }
        }
    }
}

@Composable
private fun FramedCameraDemo(onRecorded: (videoUrl: String) -> Unit) {
    var stateHolder by remember { mutableStateOf<CameraKStateHolder?>(null) }
    var message by remember { mutableStateOf("The square is the middle of the recording") }
    val configuration = remember { CameraConfiguration(cameraLens = CameraLens.FRONT) }
    val cameraState by rememberCameraKState(config = configuration, onHolder = { holder -> stateHolder = holder })
    LaunchedEffect(stateHolder) {
        stateHolder?.events?.collect { event ->
            when (event) {
                is CameraKEvent.RecordingFailed -> message = "Recording failed: ${event.exception.message}"
                is CameraKEvent.RecordingStopped -> when (val result = event.result) {
                    is VideoCaptureResult.Success -> onRecorded(result.filePath)
                    is VideoCaptureResult.Error -> message = "Recording failed: ${result.exception.message}"
                }

                else -> Unit
            }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = message)
        CustomButton(
            text = "Start",
            onClick = { stateHolder?.startRecording(VideoConfiguration(maxDurationMs = FRAMED_RECORDING_DEMO_MILLIS)) },
        )
        (cameraState as? CameraKState.Ready)?.let { ready ->
            LaunchedEffect(ready.controller) { ready.controller.applyCaptureModeSessionPreset(isVideoMode = true) }
            CameraFramePreview(
                controller = ready.controller,
                modifier = Modifier.fillMaxSize().padding(16.dp),
                onCameraUnavailable = { error -> message = "The camera did not open: ${error.message}" },
            ) {
                Box(Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(1f).border(2.dp, Color.White))
            }
        }
    }
}
