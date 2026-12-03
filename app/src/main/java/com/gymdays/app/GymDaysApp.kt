package com.gymdays.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.gymdays.app.domain.ImageUrlPolicy
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.io.IOException

private const val IMAGE_CACHE_BYTES = 100L * 1024 * 1024

@HiltAndroidApp
class GymDaysApp :
    Application(),
    SingletonImageLoader.Factory {
    /** Remote images only from the ImageUrlPolicy allowlist, no redirects, 100 MB disk cache. */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val client =
            OkHttpClient
                .Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor { chain ->
                    if (!ImageUrlPolicy.isAllowedRemote(chain.request().url.toString())) throw IOException("Image host not allowed")
                    chain.proceed(chain.request())
                }.build()
        return ImageLoader
            .Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { client })) }
            .diskCache {
                DiskCache
                    .Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(IMAGE_CACHE_BYTES)
                    .build()
            }.build()
    }
}
