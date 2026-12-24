package core.domain.camera.controller

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.util.Size
import androidx.test.ext.junit.runners.AndroidJUnit4
import core.domain.camera.enums.ImageFormat
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class ViewfinderFrameTest {

    @Test
    fun viewfinderBounds_withATallerViewAndASidewaysStream_cutsTheEmptyTop() {
        val bounds = viewfinderBounds(
            viewSize = Size(1080, 2400),
            streamSize = Size(1920, 1080),
            streamRotationDegrees = 90,
        )

        assertEquals(Rect(0, 480, 1080, 2400), bounds)
    }

    @Test
    fun viewfinderBounds_withAWiderViewAndAnUprightStream_cutsTheEmptyLeft() {
        val bounds = viewfinderBounds(
            viewSize = Size(2400, 1080),
            streamSize = Size(1920, 1080),
            streamRotationDegrees = 0,
        )

        assertEquals(Rect(480, 0, 2400, 1080), bounds)
    }

    @Test
    fun viewfinderBounds_withAViewOfTheSameShape_keepsTheWholeView() {
        val bounds = viewfinderBounds(
            viewSize = Size(1080, 1920),
            streamSize = Size(1280, 720),
            streamRotationDegrees = 270,
        )

        assertEquals(Rect(0, 0, 1080, 1920), bounds)
    }

    @Test
    fun toPhotoBytes_withJpeg_returnsAJpegOfTheSameSize() {
        assertEncodedPhoto(ImageFormat.JPEG, expectedMimeType = "image/jpeg")
    }

    @Test
    fun toPhotoBytes_withPng_returnsAPngOfTheSameSize() {
        assertEncodedPhoto(ImageFormat.PNG, expectedMimeType = "image/png")
    }

    private fun assertEncodedPhoto(imageFormat: ImageFormat, expectedMimeType: String) {
        val bytes = Bitmap.createBitmap(90, 160, Bitmap.Config.ARGB_8888).toPhotoBytes(imageFormat)

        val decodedPhoto = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodedPhoto)
        assertEquals(expectedMimeType, decodedPhoto.outMimeType)
        assertEquals(Size(90, 160), Size(decodedPhoto.outWidth, decodedPhoto.outHeight))
    }
}
