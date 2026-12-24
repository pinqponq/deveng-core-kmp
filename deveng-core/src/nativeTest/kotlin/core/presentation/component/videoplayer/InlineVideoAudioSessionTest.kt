package core.presentation.component.videoplayer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionCategoryRecord
import platform.AVFAudio.AVAudioSessionCategorySoloAmbient

class InlineVideoAudioSessionTest {

    @Test
    fun categoryForSound_withTheDefaultCategory_isPlayback() {
        assertEquals(AVAudioSessionCategoryPlayback, categoryForSound(AVAudioSessionCategorySoloAmbient))
    }

    @Test
    fun categoryForSound_duringACallOrRecording_keepsTheCategory() {
        assertNull(categoryForSound(AVAudioSessionCategoryPlayAndRecord))
        assertNull(categoryForSound(AVAudioSessionCategoryRecord))
    }

    @Test
    fun categoryWithoutSound_withTheDefaultCategory_letsOtherMusicPlayOn() {
        assertEquals(AVAudioSessionCategoryAmbient, categoryWithoutSound(AVAudioSessionCategorySoloAmbient, null))
    }

    @Test
    fun categoryWithoutSound_afterTheLastSound_returnsToTheCategoryFromBefore() {
        assertEquals(AVAudioSessionCategoryAmbient, categoryWithoutSound(AVAudioSessionCategoryPlayback, AVAudioSessionCategoryAmbient))
        assertEquals(AVAudioSessionCategoryAmbient, categoryWithoutSound(AVAudioSessionCategoryPlayback, AVAudioSessionCategorySoloAmbient))
    }

    @Test
    fun categoryWithoutSound_whenACallStartedMeanwhile_keepsTheCallsCategory() {
        assertNull(categoryWithoutSound(AVAudioSessionCategoryPlayAndRecord, AVAudioSessionCategoryAmbient))
    }
}
