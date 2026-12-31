@file:OptIn(ExperimentalForeignApi::class, InternalCoreApi::class)

package core.presentation.component.videoplayer

import core.util.CustomLogger
import core.util.InternalCoreApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionCategoryRecord
import platform.AVFAudio.AVAudioSessionCategorySoloAmbient
import platform.Foundation.NSError

/**
 * iOS has one audio category for the whole app. The default one stops the music of other apps as soon as a video plays,
 * also a muted one, and it is silent while the silent switch is on. The category from before the sound is put back when
 * the last video with sound is muted or gone. Used on the main thread only.
 */
@InternalCoreApi
object InlineVideoAudioSession {
    private val playersWithSound = mutableSetOf<Any>()
    private var categoryBeforeSound: String? = null

    fun prepareFor(player: Any, isMuted: Boolean) {
        if (isMuted) {
            stopSound(player)
        } else if (playersWithSound.add(player) && playersWithSound.size == 1) {
            categoryBeforeSound = currentCategory()
            change(categoryForSound(currentCategory()))
        }
    }

    fun stopSound(player: Any) {
        val wasLastWithSound = playersWithSound.remove(player) && playersWithSound.isEmpty()
        change(categoryWithoutSound(currentCategory(), categoryBeforeSound.takeIf { wasLastWithSound }))
        if (wasLastWithSound) categoryBeforeSound = null
    }

    private fun currentCategory(): String? = AVAudioSession.sharedInstance().category

    private fun change(category: String?) {
        if (category == null) return
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            if (!AVAudioSession.sharedInstance().setCategory(category, error = error.ptr)) {
                CustomLogger.log("Inline video could not use the audio category $category: ${error.value}")
            }
        }
    }
}

private val RECORDING_CATEGORIES = setOf(AVAudioSessionCategoryPlayAndRecord, AVAudioSessionCategoryRecord)

/** Null keeps the current category. A call or a recording is never interrupted. */
internal fun categoryForSound(currentCategory: String?): String? =
    AVAudioSessionCategoryPlayback.takeIf { currentCategory != it && currentCategory !in RECORDING_CATEGORIES }

/** Null keeps the current category, for example when the app itself changed it while the video had sound. */
internal fun categoryWithoutSound(currentCategory: String?, categoryBeforeSound: String?): String? {
    val category = if (currentCategory == AVAudioSessionCategoryPlayback) categoryBeforeSound else currentCategory
    val categoryWithMusicOfOtherApps = if (category == AVAudioSessionCategorySoloAmbient) AVAudioSessionCategoryAmbient else category
    return categoryWithMusicOfOtherApps.takeIf { it != currentCategory }
}
