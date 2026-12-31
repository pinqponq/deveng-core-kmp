package core.videotrim.internal

import core.videotrim.fake.FakeImageBitmap
import core.videotrim.fake.FakeVideoThumbnailLoader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

class VideoThumbnailCacheTest {
    private val loader = FakeVideoThumbnailLoader(createThumbnail = { FakeImageBitmap() })

    @Test
    fun showTimes_loadsOnlyThoseTimesAndEachOnce() = runTest {
        val cache = createCache()

        cache.showAndWait(listOf(0, 10, 20))
        cache.showAndWait(listOf(10, 20, 30))

        assertEquals(listOf<Long>(0, 10, 20, 30), loader.loadedTimesMillis)
    }

    @Test
    fun showTimes_beforeTheEarlierOnesAreLoaded_skipsTheEarlierOnes() = runTest {
        val cache = createCache()

        cache.showTimes(listOf(0, 10))
        cache.showAndWait(listOf(500))

        assertEquals(listOf<Long>(500), loader.loadedTimesMillis)
    }

    @Test
    fun findImage_forTimeWithoutPicture_returnsTheNearestOne() = runTest {
        val cache = createCache()
        assertNull(cache.imageNear(0))
        loader.unreadableTimesMillis += 90

        cache.showAndWait(listOf(0, 100, 90))

        assertSame(cache.imageNear(100), cache.imageNear(90))
        assertSame(cache.imageNear(0), cache.imageNear(20))
        assertTrue(cache.imageNear(0) !== cache.imageNear(100))
    }

    @Test
    fun showTimes_withManyPictures_forgetsTheFarthestOnes() = runTest {
        val cache = createCache()
        cache.showAndWait((0L..79L).toList())
        cache.showAndWait(listOf(80, 81))
        loader.loadedTimesMillis.clear()

        cache.showAndWait(listOf(0, 1, 2, 79))

        assertEquals(listOf<Long>(0, 1), loader.loadedTimesMillis)
    }

    @Test
    fun release_forgetsPicturesAndStopsLoading() = runTest {
        val cache = createCache()
        cache.showAndWait(listOf(0))
        assertNotNull(cache.imageNear(0))

        cache.showTimes(listOf(10))
        cache.release()
        runCurrent()

        assertNull(cache.imageNear(0))
        assertEquals(listOf<Long>(0), loader.loadedTimesMillis)
        assertTrue(loader.isReleased)
    }

    private fun TestScope.createCache() = VideoThumbnailCache(loader, scope = this)

    private fun VideoThumbnailCache.showAndWait(timesMillis: List<Long>) {
        showTimes(timesMillis)
        testScope.runCurrent()
    }

    private lateinit var testScope: TestScope

    private fun runTest(testBody: suspend TestScope.() -> Unit) = kotlinx.coroutines.test.runTest {
        testScope = this
        testBody()
    }
}
