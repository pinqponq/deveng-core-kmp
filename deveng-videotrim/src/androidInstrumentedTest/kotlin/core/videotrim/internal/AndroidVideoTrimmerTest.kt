package core.videotrim.internal

import android.graphics.Color
import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidVideoTrimmerTest : VideoTrimmerPlatformTest() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    override fun createFileReader(): VideoFileReader = AndroidVideoFileReader(context)

    override fun createPartEncoder(): VideoPartEncoder = AndroidVideoPartEncoder(context)

    @Test
    fun loadThumbnail_afterRelease_isNull() = runBlocking {
        val loader = createThumbnailLoader(writeFile("released.mov", testVideoBytes()))
        loader.release()

        assertNull(loader.load(0))
    }

    override fun createThumbnailLoader(path: String): VideoThumbnailLoader =
        AndroidVideoThumbnailLoader(context, path.toVideoUri(), TEST_THUMBNAIL_HEIGHT_PIXELS)

    override fun writeFile(name: String, bytes: ByteArray): String =
        File(context.cacheDir, name).apply { writeBytes(bytes) }.absolutePath

    override fun findFilesStartingWith(path: String): List<String> =
        File(path).parentFile?.listFiles().orEmpty().map(File::getPath).filter { it.startsWith(path) }

    override fun readGreenPictures(path: String): List<Boolean> {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            val pictureCount = checkNotNull(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)).toInt()

            return List(pictureCount) { index ->
                val picture = checkNotNull(retriever.getFrameAtIndex(index))
                val color = picture.getPixel(picture.width / 2, picture.height / 2)
                Color.green(color) > Color.red(color)
            }
        } finally {
            retriever.release()
        }
    }
}
