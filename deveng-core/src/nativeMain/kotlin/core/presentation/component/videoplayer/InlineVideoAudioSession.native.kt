@file:OptIn(ExperimentalForeignApi::class)

package core.presentation.component.videoplayer

import core.util.CustomLogger
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionCategorySoloAmbient

/**
 * The default category stops the music of other apps as soon as a video plays, also a muted one, and it is silent
 * while the silent switch is on. A call or recording uses the "play and record" category, which is left alone.
 */
internal fun useInlineVideoAudioSession(isMuted: Boolean) {
    val session = AVAudioSession.sharedInstance()
    val category = inlineVideoAudioCategory(currentCategory = session.category, isMuted = isMuted) ?: return
    if (!session.setCategory(category, error = null)) {
        CustomLogger.log("Inline video could not use the audio session category $category")
    }
}

/** The category to change to, or null when the current one stays. */
internal fun inlineVideoAudioCategory(currentCategory: String?, isMuted: Boolean): String? = when {
    currentCategory == AVAudioSessionCategoryPlayAndRecord -> null
    !isMuted && currentCategory != AVAudioSessionCategoryPlayback -> AVAudioSessionCategoryPlayback
    isMuted && currentCategory == AVAudioSessionCategorySoloAmbient -> AVAudioSessionCategoryAmbient
    else -> null
}
