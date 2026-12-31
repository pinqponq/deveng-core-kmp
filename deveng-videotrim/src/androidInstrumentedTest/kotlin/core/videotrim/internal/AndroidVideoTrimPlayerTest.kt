package core.videotrim.internal

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.runner.RunWith

private const val LONGEST_TEST_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
class AndroidVideoTrimPlayerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var player: AndroidVideoTrimPlayer

    @BeforeTest
    fun createPlayer() = runBlocking(Dispatchers.Main) {
        val video = File(context.cacheDir, "player.mov").apply { writeBytes(testVideoBytes()) }
        player = AndroidVideoTrimPlayer(context, video.absolutePath.toVideoUri())
    }

    @AfterTest
    fun releasePlayer() = runBlocking(Dispatchers.Main) { player.release() }

    @Test
    fun seekTo_withoutAVisiblePicture_returnsAtThatTime() = runBlocking(Dispatchers.Main) {
        withTimeout(LONGEST_TEST_MILLIS) { player.seekTo(1_500) }

        assertEquals(1_500, player.positionMillis)
    }

    @Test
    fun isPaused_followsPlayAndPause() = runBlocking(Dispatchers.Main) {
        assertTrue(player.isPaused)

        player.play()
        assertFalse(player.isPaused)

        player.pause()
        assertTrue(player.isPaused)
    }
}
