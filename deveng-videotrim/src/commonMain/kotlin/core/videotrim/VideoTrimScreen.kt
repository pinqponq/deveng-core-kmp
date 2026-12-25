package core.videotrim

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import core.videotrim.internal.VideoTrimController
import core.videotrim.internal.VideoTrimPlatform
import core.videotrim.internal.component.VideoTrimScreenContent
import core.videotrim.internal.rememberVideoTrimPlatform

/**
 * Lets the user choose a part of a video and writes that part into a new file.
 *
 * The timeline shows thumbnails between two handles. While a handle is dragged the video shows the picture under it. The
 * selection plays in a loop, a tap inside it plays from there, and two fingers zoom the timeline for fine adjustment. The
 * user cannot confirm a selection that is over [limits]. The first selection is the longest one within them.
 *
 * Works on Android and iOS. On the web and on desktop the screen shows [VideoTrimTexts.unsupported].
 *
 * @param sourcePath Path of a file, a `file://` address, or on Android a `content://` address.
 * @param limits Limits of the result.
 * @param texts Every text of the screen.
 * @param onTrimmed Called with the new file. The screen stays open until the caller removes it.
 * @param onClose Called when the user taps the close button.
 * @param modifier Modifier to be applied to the screen.
 * @param theme Colors and sizes of the screen.
 */
@Composable
fun VideoTrimScreen(
    sourcePath: String,
    limits: VideoTrimLimits,
    texts: VideoTrimTexts,
    onTrimmed: (VideoTrimResult.Success) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    theme: VideoTrimTheme = VideoTrimDefaults.theme(),
) {
    VideoTrimScreen(
        platform = rememberVideoTrimPlatform(),
        sourcePath = sourcePath,
        limits = limits,
        texts = texts,
        onTrimmed = onTrimmed,
        onClose = onClose,
        modifier = modifier,
        theme = theme,
    )
}

/** The trimmer of this platform, for cutting a video without [VideoTrimScreen]. */
@Composable
fun rememberVideoTrimmer(): VideoTrimmer = rememberVideoTrimPlatform().trimmer

@Composable
internal fun VideoTrimScreen(
    platform: VideoTrimPlatform,
    sourcePath: String,
    limits: VideoTrimLimits,
    texts: VideoTrimTexts,
    onTrimmed: (VideoTrimResult.Success) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
    theme: VideoTrimTheme,
) {
    val scope = rememberCoroutineScope()
    val currentOnTrimmed by rememberUpdatedState(onTrimmed)
    val controller = remember(platform, sourcePath, limits) {
        VideoTrimController(sourcePath, limits, platform, scope, onTrimmed = { currentOnTrimmed(it) })
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(controller) { controller.load() }

    DisposableEffect(controller, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) controller.pause() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(controller) {
        onDispose(controller::release)
    }

    VideoTrimScreenContent(
        controller = controller,
        createThumbnailLoader = { heightPixels -> platform.createThumbnailLoader(sourcePath, heightPixels) },
        texts = texts,
        theme = theme,
        onClose = onClose,
        modifier = modifier,
    )
}
