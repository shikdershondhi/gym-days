package com.gymdays.app.data.io

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageSanitizerTest {
    @get:Rule val temp = TemporaryFolder()
    private val output get() = File(temp.root, "output.jpg")

    private fun jpeg(
        width: Int = 128,
        height: Int = 64,
    ): File =
        temp.newFile("input.jpg").also { file ->
            file.outputStream().use {
                Bitmap
                    .createBitmap(
                        width,
                        height,
                        Bitmap.Config.ARGB_8888,
                    ).compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
        }

    @Test fun downscalesLargeImage() {
        jpeg().inputStream().use { ImageSanitizer.sanitize(it, output, maxPx = 32).getOrThrow() }
        assertEquals(32, BitmapFactory.decodeFile(output.path).width)
    }

    @Test fun rejectsOversizeInput() {
        jpeg().inputStream().use { assertTrue(ImageSanitizer.sanitize(it, output, maxInputBytes = 32).isFailure) }
        assertFalse(output.exists())
    }

    @Test fun rejectsHugeDimensions() {
        jpeg(8200, 2).inputStream().use { assertTrue(ImageSanitizer.sanitize(it, output).isFailure) }
    }

    @Test fun rejectsNonImage() {
        assertTrue(ImageSanitizer.sanitize(byteArrayOf(42, 7, 3).inputStream(), output).isFailure)
        assertFalse(output.exists())
    }

    @Test fun outputHasNoExif() {
        val input = jpeg()
        ExifInterface(input.path).apply {
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "0/1,0/1,1/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            saveAttributes()
        }
        assertNotNull(ExifInterface(input.path).getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        input.inputStream().use { ImageSanitizer.sanitize(it, output).getOrThrow() }
        assertNull(ExifInterface(output.path).getAttribute(ExifInterface.TAG_GPS_LATITUDE))
    }
}
