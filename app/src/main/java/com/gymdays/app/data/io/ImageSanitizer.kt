package com.gymdays.app.data.io

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

object ImageSanitizer {
    fun sanitize(
        input: InputStream,
        outFile: File,
        maxPx: Int = 2048,
        maxInputBytes: Long = 10_000_000,
    ): Result<File> =
        runCatching {
            require(maxPx > 0 && maxInputBytes > 0)
            val stream = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val remaining = maxInputBytes - stream.size()
                require(remaining > 0) { "Photo reaches the input size limit" }
                val n = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                if (n < 0) break
                require(n > 0)
                stream.write(buffer, 0, n)
            }
            val bytes = stream.toByteArray()
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            require(options.outWidth in 1..8192 && options.outHeight in 1..8192) { "Unsupported photo dimensions" }
            val longest = maxOf(options.outWidth, options.outHeight)
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            while (longest / (2 * options.inSampleSize) >= maxPx) options.inSampleSize *= 2
            val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "Unreadable photo" }
            try {
                val dimension = maxOf(bitmap.width, bitmap.height)
                val scaled =
                    if (dimension <=
                        maxPx
                    ) {
                        bitmap
                    } else {
                        Bitmap.createScaledBitmap(
                            bitmap,
                            (bitmap.width.toLong() * maxPx / dimension).toInt().coerceAtLeast(1),
                            (
                                bitmap.height.toLong() *
                                    maxPx /
                                    dimension
                            ).toInt().coerceAtLeast(1),
                            true,
                        )
                    }
                try {
                    outFile.parentFile?.mkdirs()
                    check(outFile.createNewFile())
                    try {
                        outFile.outputStream().use { check(scaled.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
                    } catch (failure: Throwable) {
                        outFile.delete()
                        throw failure
                    }
                } finally {
                    if (scaled !== bitmap) scaled.recycle()
                }
            } finally {
                bitmap.recycle()
            }
            outFile
        }
}
