package com.gymdays.app.data.io

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import kotlinx.coroutines.CancellationException
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.math.roundToInt

object ImageSanitizer {
    fun sanitize(
        input: InputStream,
        outFile: File,
        maxPx: Int = 2048,
        maxInputBytes: Long = 10_000_000,
        quality: Int = 85,
    ): Result<File> =
        runCatching {
            require(maxPx > 0 && maxInputBytes > 0)
            val bytes = readLimited(input, maxInputBytes)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            require(options.outWidth in 1..8192 && options.outHeight in 1..8192) { "Unsupported photo dimensions" }
            val longest = maxOf(options.outWidth, options.outHeight)
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            while (longest / (2 * options.inSampleSize) >= maxPx) options.inSampleSize *= 2
            val matrix = orientationMatrix(bytes)
            val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "Unreadable photo" }
            try {
                val bounds = RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
                matrix.mapRect(bounds)
                matrix.postTranslate(-bounds.left, -bounds.top)
                val scale = minOf(1f, maxPx / maxOf(bounds.width(), bounds.height()))
                val width = (bounds.width() * scale).roundToInt().coerceAtLeast(1)
                val height = (bounds.height() * scale).roundToInt().coerceAtLeast(1)
                matrix.postScale(width / bounds.width(), height / bounds.height())
                val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(output)
                    canvas.drawColor(Color.WHITE)
                    canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
                    writeJpeg(output, outFile, quality)
                } finally {
                    output.recycle()
                }
            } finally {
                bitmap.recycle()
            }
            outFile
        }.onFailure { if (it is CancellationException) throw it }

    private fun readLimited(
        input: InputStream,
        maxBytes: Long,
    ): ByteArray {
        val stream = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val remaining = maxBytes - stream.size()
            val requested = minOf(remaining, buffer.size.toLong()).toInt().coerceAtLeast(1)
            val count = input.read(buffer, 0, requested)
            if (count < 0) return stream.toByteArray()
            require(count > 0 && count <= remaining) { "Photo exceeds the input size limit" }
            stream.write(buffer, 0, count)
        }
    }

    private fun orientationMatrix(bytes: ByteArray): Matrix {
        val orientation =
            try {
                ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
        return Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    setRotate(90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    setRotate(90f)
                    postScale(1f, -1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            }
        }
    }

    private fun writeJpeg(
        bitmap: Bitmap,
        outFile: File,
        quality: Int,
    ) {
        outFile.parentFile?.mkdirs()
        check(outFile.createNewFile())
        try {
            outFile.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it)) }
        } catch (failure: Throwable) {
            outFile.delete()
            throw failure
        }
    }
}
