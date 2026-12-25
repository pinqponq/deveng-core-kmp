package core.videotrim.internal.component

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import core.videotrim.TestTheme
import core.videotrim.internal.VideoTimeRange
import kotlin.test.Test
import kotlin.test.assertEquals

private const val WIDTH = 240
private const val HEIGHT = 40
private const val MIDDLE = 20

/** The handles are 20 px wide, which leaves 200 px for the 200 seconds of the video: one second is one pixel. */
class VideoTimelineDrawingTest {
    private val wholeVideo = VideoTimeRange(0, 200_000)
    private val middlePart = VideoTimeRange(60_000, 140_000)
    private val geometry = VideoTimelineGeometry(widthPixels = WIDTH.toFloat(), handleWidthPixels = 20f)

    @Test
    fun thumbnails_fillTheirPartsBetweenTheHandles() {
        val left = createImage(10, 10, Color.Red)
        val pixels = draw {
            drawThumbnails(listOf(VideoTimeRange(0, 100_000), VideoTimeRange(100_000, 200_000)), middlePart, wholeVideo, geometry, TestTheme) {
                left.takeIf { _ -> it == 0L }
            }
        }

        assertEquals(EMPTY, pixels[18, MIDDLE])
        assertEquals(Color.Red, pixels[21, MIDDLE])
        assertEquals(Color.Red, pixels[118, MIDDLE])
        assertEquals(TestTheme.timelineBackgroundColor, pixels[123, MIDDLE])
        assertEquals(TestTheme.timelineBackgroundColor, pixels[218, MIDDLE])
        assertEquals(EMPTY, pixels[221, MIDDLE])
        assertEquals(EMPTY, pixels[21, 1], "The corner is round")
        assertEquals(EMPTY, pixels[218, 38], "The corner is round")
        assertEquals(TestTheme.timelineBackgroundColor, pixels[210, 1])
    }

    @Test
    fun thumbnails_nextToAHandle_haveNoRoundCorner() {
        val pixels = draw { drawThumbnails(emptyList(), wholeVideo, wholeVideo, geometry, TestTheme) { null } }

        listOf(20 to 0, 20 to 39, 219 to 0, 219 to 39).forEach { (x, y) ->
            assertEquals(TestTheme.timelineBackgroundColor, pixels[x, y])
        }
    }

    @Test
    fun thumbnail_isCutAroundItsMiddleToKeepItsShape() {
        // 40 px of a 100 px high part show the middle 40 % of a tall picture and the full width.
        val tall = createImage(100, 100, Color.Red).also { image ->
            Canvas(image).drawRect(0f, 40f, 100f, 60f, Paint().apply { color = Color.Blue })
        }
        val wide = createImage(100, 100, Color.Red).also { image ->
            Canvas(image).drawRect(40f, 0f, 60f, 100f, Paint().apply { color = Color.Blue })
        }

        val tallPixels = draw { drawThumbnails(listOf(VideoTimeRange(50_000, 150_000)), middlePart, wholeVideo, geometry, TestTheme) { tall } }
        assertEquals(Color.Red, tallPixels[120, 5])
        assertEquals(Color.Blue, tallPixels[120, 12])
        assertEquals(Color.Blue, tallPixels[72, 27])
        assertEquals(Color.Red, tallPixels[120, 35])

        val widePixels = draw { drawThumbnails(listOf(VideoTimeRange(50_000, 70_000)), middlePart, wholeVideo, geometry, TestTheme) { wide } }
        assertEquals(Color.Red, widePixels[72, MIDDLE])
        assertEquals(Color.Blue, widePixels[80, MIDDLE])
        assertEquals(Color.Red, widePixels[88, MIDDLE])
    }

    @Test
    fun selection_hasBordersAndHandlesAndDarkensTheRest() {
        val pixels = draw { drawSelection(middlePart, wholeVideo, geometry, TestTheme) }

        assertEquals(TestTheme.unselectedPartColor, pixels[40, MIDDLE])
        assertEquals(TestTheme.selectionColor, pixels[62, MIDDLE])
        assertEquals(TestTheme.selectionColor, pixels[78, MIDDLE])
        assertEquals(EMPTY, pixels[82, MIDDLE])
        assertEquals(TestTheme.selectionColor, pixels[120, 2])
        assertEquals(EMPTY, pixels[120, 6])
        assertEquals(EMPTY, pixels[120, 33])
        assertEquals(TestTheme.selectionColor, pixels[120, 38])
        assertEquals(EMPTY, pixels[158, MIDDLE])
        assertEquals(TestTheme.selectionColor, pixels[162, MIDDLE])
        assertEquals(TestTheme.selectionColor, pixels[178, MIDDLE])
        assertEquals(TestTheme.unselectedPartColor, pixels[190, MIDDLE])
        assertEquals(EMPTY, pixels[230, MIDDLE])
    }

    @Test
    fun selection_wherePartsAreOutsideTheWindow_endsWithThePictures() {
        val pixels = draw { drawSelection(wholeVideo, VideoTimeRange(50_000, 150_000), geometry, TestTheme) }

        listOf(2, 38).forEach { y ->
            assertEquals(EMPTY, pixels[17, y])
            assertEquals(TestTheme.selectionColor, pixels[30, y])
            assertEquals(TestTheme.selectionColor, pixels[210, y])
            assertEquals(EMPTY, pixels[222, y])
        }
        assertEquals(EMPTY, pixels[20, 0], "The corner is round like the one of the pictures")
        assertEquals(EMPTY, pixels[219, 39], "The corner is round like the one of the pictures")
        assertEquals(EMPTY, pixels[10, MIDDLE])
        assertEquals(EMPTY, pixels[230, MIDDLE])
    }

    @Test
    fun selection_atTheEdge_leavesNoGapBeforeTheHandles() {
        val pixels = draw { drawSelection(wholeVideo, wholeVideo, geometry, TestTheme) }

        listOf(20, 219).forEach { x ->
            assertEquals(TestTheme.selectionColor, pixels[x, 0])
            assertEquals(TestTheme.selectionColor, pixels[x, 39])
        }
    }

    @Test
    fun handles_haveAGripInTheMiddleAndRoundOuterCorners() {
        val pixels = draw { drawSelection(wholeVideo, wholeVideo, geometry, TestTheme) }

        listOf(10, 230).forEach { x ->
            assertEquals(TestTheme.selectionGripColor, pixels[x, MIDDLE])
            assertEquals(TestTheme.selectionGripColor, pixels[x, 15])
            assertEquals(TestTheme.selectionGripColor, pixels[x, 24])
            assertEquals(TestTheme.selectionColor, pixels[x, 10])
            assertEquals(TestTheme.selectionColor, pixels[x, 30])
            assertEquals(TestTheme.selectionColor, pixels[x - 4, MIDDLE])
            assertEquals(TestTheme.selectionColor, pixels[x + 4, MIDDLE])
        }
        listOf(0, 239).forEach { x ->
            assertEquals(EMPTY, pixels[x, 0])
            assertEquals(EMPTY, pixels[x, 39])
        }
        listOf(19, 220).forEach { x ->
            assertEquals(TestTheme.selectionColor, pixels[x, 0])
            assertEquals(TestTheme.selectionColor, pixels[x, 39])
        }
    }

    @Test
    fun playhead_isCenteredOnItsTime() {
        val pixels = draw { drawPlayhead(100_000, wholeVideo, geometry, TestTheme) }

        assertEquals(EMPTY, pixels[117, MIDDLE])
        assertEquals(TestTheme.playheadColor, pixels[118, MIDDLE])
        assertEquals(TestTheme.playheadColor, pixels[121, MIDDLE])
        assertEquals(EMPTY, pixels[122, MIDDLE])
        assertEquals(TestTheme.playheadColor, pixels[120, 38])
    }

    @Test
    fun playhead_outsideTheWindow_isNotDrawn() {
        val pixels = draw { drawPlayhead(100_000, VideoTimeRange(0, 99_000), geometry, TestTheme) }

        assertEquals(setOf(EMPTY), (0 until WIDTH).map { pixels[it, MIDDLE] }.toSet())
    }

    private fun draw(block: DrawScope.() -> Unit): PixelMap {
        val image = ImageBitmap(WIDTH, HEIGHT)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(WIDTH.toFloat(), HEIGHT.toFloat()), block)

        return image.toPixelMap()
    }

    private fun createImage(width: Int, height: Int, color: Color): ImageBitmap = ImageBitmap(width, height).also { image ->
        Canvas(image).drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.color = color })
    }

    private companion object {
        val EMPTY = Color.Transparent
    }
}
