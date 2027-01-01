package core.testing

import androidx.compose.ui.graphics.Color
import java.io.File
import org.junit.Assume.assumeTrue

/**
 * A two-second video with sound for tests that play a real file with the decoder of the operating system. The left
 * half is red and the right half blue; in the last second the colors are swapped. The tests run only on macOS: Linux
 * needs an installed GStreamer, and nobody has run them on Windows yet.
 */
internal class TestVideo {
    private var file: File? = null

    val path: String
        get() = checkNotNull(file) { "create() has to be called first" }.path

    fun create() {
        assumeTrue(System.getProperty("os.name").startsWith("Mac"))
        // The space covers paths such as "Application Support".
        val newFile = File.createTempFile("two colors", ".mp4")
        file = newFile
        checkNotNull(TestVideo::class.java.getResourceAsStream(RESOURCE)).use { video ->
            newFile.outputStream().use(video::copyTo)
        }
    }

    fun delete() {
        file?.delete()
    }

    companion object {
        private const val RESOURCE = "/video/two_colors.mp4"
        private const val STRONG = 0.7f
        private const val WEAK = 0.3f

        fun isRed(color: Color): Boolean = color.red > STRONG && color.blue < WEAK && color.green < WEAK

        fun isBlue(color: Color): Boolean = color.blue > STRONG && color.red < WEAK && color.green < WEAK
    }
}
