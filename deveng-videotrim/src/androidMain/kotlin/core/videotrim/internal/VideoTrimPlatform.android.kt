package core.videotrim.internal

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimmer
import java.io.File

@Composable
internal actual fun rememberVideoTrimPlatform(): VideoTrimPlatform {
    val context = LocalContext.current.applicationContext

    return remember(context) { AndroidVideoTrimPlatform(context) }
}

private class AndroidVideoTrimPlatform(private val context: Context) : VideoTrimPlatform {
    override val trimmer: VideoTrimmer = SizeLimitedVideoTrimmer(
        fileReader = AndroidVideoFileReader(context),
        partEncoder = AndroidVideoPartEncoder(context),
    )

    override fun createPlayer(sourcePath: String, metadata: VideoMetadata): VideoTrimPlayer =
        AndroidVideoTrimPlayer(context, sourcePath.toVideoUri())

    override fun createThumbnailLoader(sourcePath: String, heightPixels: Int): VideoThumbnailLoader =
        AndroidVideoThumbnailLoader(context, sourcePath.toVideoUri(), heightPixels)
}

internal fun String.toVideoUri(): Uri = if (startsWith("/")) Uri.fromFile(File(this)) else toUri()

internal actual fun Modifier.excludeFromSystemGestures(): Modifier = systemGestureExclusion()
