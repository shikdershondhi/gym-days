package com.gymdays.app.data.io

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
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
import java.io.ByteArrayOutputStream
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
        jpeg().inputStream().use { ImageSanitizer.sanitize(it, output, maxPx = 48).getOrThrow() }
        val result = BitmapFactory.decodeFile(output.path)
        assertEquals(48, result.width)
        assertEquals(24, result.height)
    }

    @Test fun appliesOrientationBeforeDroppingMetadata() {
        val input = jpeg()
        ExifInterface(input.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, "6")
            saveAttributes()
        }
        input.inputStream().use { ImageSanitizer.sanitize(it, output).getOrThrow() }
        val result = BitmapFactory.decodeFile(output.path)
        assertEquals(64, result.width)
        assertEquals(128, result.height)
    }

    @Test fun allExifOrientationsPlaceCornersCorrectly() {
        val levels = listOf(32, 96, 160, 224)
        val bitmap = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val level = levels[(y / 16) * 2 + x / 32]
                bitmap.setPixel(x, y, Color.rgb(level, level, level))
            }
        }
        val input = temp.newFile("corners.jpg")
        input.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        bitmap.recycle()
        // Source quadrants in output reading order (top left through bottom right).
        val layouts = listOf("0123", "1032", "3210", "2301", "0213", "2031", "3120", "1302")
        layouts.forEachIndexed { index, expected ->
            val orientation = index + 1
            ExifInterface(input.path).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                saveAttributes()
            }
            val file = File(temp.root, "oriented-$orientation.jpg")
            input.inputStream().use { ImageSanitizer.sanitize(it, file).getOrThrow() }
            val result = BitmapFactory.decodeFile(file.path)
            expected.forEachIndexed { quadrant, source ->
                val x = result.width * (1 + 2 * (quadrant % 2)) / 4
                val y = result.height * (1 + 2 * (quadrant / 2)) / 4
                val actual = Color.red(result.getPixel(x, y))
                assertTrue("Orientation $orientation, quadrant $quadrant", kotlin.math.abs(actual - levels[source.digitToInt()]) <= 4)
            }
            result.recycle()
        }
    }

    @Test fun acceptsExactByteLimitOnly() {
        val bytes = jpeg().readBytes()
        val limit = bytes.size.toLong()
        assertTrue(ImageSanitizer.sanitize((bytes + 0.toByte()).inputStream(), output, maxInputBytes = limit).isFailure)
        assertFalse(output.exists())
        assertTrue(ImageSanitizer.sanitize(bytes.inputStream(), output, maxInputBytes = limit).isSuccess)
    }

    @Test fun transparentPngHasWhiteBackground() {
        val bytes = ByteArrayOutputStream()
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.TRANSPARENT)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)
        bitmap.recycle()
        ImageSanitizer.sanitize(bytes.toByteArray().inputStream(), output).getOrThrow()
        val pixel = BitmapFactory.decodeFile(output.path).getPixel(8, 8)
        assertTrue(listOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel)).all { it >= 250 })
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

    @Test fun malformedExifKeepsDecodablePixels() {
        val bytes = jpeg().readBytes()
        val badExif = byteArrayOf(-1, -31, 0, 12, 69, 120, 105, 102, 0, 0, 73, 73, -1, -1)
        val damaged = bytes.take(2).toByteArray() + badExif + bytes.drop(2).toByteArray()
        ImageSanitizer.sanitize(damaged.inputStream(), output).getOrThrow()
        assertEquals(128, BitmapFactory.decodeFile(output.path).width)
    }
}
