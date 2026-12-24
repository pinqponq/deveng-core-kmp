package core.presentation.component.videoplayer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Plays a short video inside other content, for example in a list row, without any controls. The video fills its
 * bounds and is cut where its shape differs, and it follows the clip, scrolling and overlays of the content around it.
 * For a full-screen video with controls use [core.presentation.component.mediaviewer.MediaViewer].
 *
 * Before the first picture is ready the player shows nothing. Draw a poster over it until [onFirstFrameShown].
 *
 * The player does not stop by itself when the app goes to the background: set [isPlaying] to false then.
 *
 * A video with sound pauses the music of other apps. When another app then takes the sound, the video plays on silently.
 * On iOS a muted video lets the music of other apps play on, and the sound is heard also when the silent switch is on.
 * On the web the element is placed behind the Compose canvas, like [core.presentation.component.mediaviewer.MediaViewerVideoPage]
 * does, so an ancestor with an alpha below 1 hides it.
 *
 * @param videoUrl Address of the video: a web address, a path of a file on the device, or on the web a `blob:` address.
 * @param videoContentDescription Accessibility description of the video.
 * @param modifier Modifier to be applied to the player. It has to set the size.
 * @param isPlaying Whether the video plays. A paused video keeps its picture.
 * @param isMuted Whether the sound is off.
 * @param isLooping Whether the video starts again at its end.
 * @param onFirstFrameShown Called when the first picture of [videoUrl] is visible.
 * @param onPlaybackFailed Called when [videoUrl] cannot be played.
 */
@Composable
expect fun InlineVideoPlayer(
    videoUrl: String,
    videoContentDescription: String,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    isMuted: Boolean = true,
    isLooping: Boolean = true,
    onFirstFrameShown: () -> Unit = {},
    onPlaybackFailed: (error: Throwable) -> Unit = {},
)
