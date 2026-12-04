package com.gymdays.app.data.update

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI

internal interface UpdateHttp {
    suspend fun <T> get(
        url: String,
        read: suspend (InputStream, Long) -> T,
    ): T
}

private val updateHosts =
    setOf("github.com", "api.github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")

internal fun isAllowedUpdateUrl(uri: URI): Boolean =
    uri.scheme.equals("https", ignoreCase = true) &&
        uri.host?.lowercase() in updateHosts &&
        uri.rawUserInfo == null &&
        (uri.port == -1 || uri.port == 443)

internal class GitHubUpdateHttp(
    private val open: (URI) -> HttpURLConnection = { it.toURL().openConnection() as HttpURLConnection },
) : UpdateHttp {
    override suspend fun <T> get(
        url: String,
        read: suspend (InputStream, Long) -> T,
    ): T {
        var uri = URI.create(url)
        repeat(6) {
            currentCoroutineContext().ensureActive()
            if (!isAllowedUpdateUrl(uri)) throw UpdateException("GitHub returned an unsupported update URL.")
            val connection = open(uri)
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.useCaches = false
                connection.setRequestProperty("User-Agent", "GymDays-UpdateCheck")
                when (connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        return connection.inputStream.use { read(it, connection.contentLengthLong) }
                    }
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location")
                        if (location == null) throw UpdateException("GitHub returned an invalid update redirect.")
                        uri = uri.resolve(location)
                    }
                    HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
                        throw UpdateException("GitHub is limiting update requests. Try again later.")
                    }
                    else -> throw UpdateException("GitHub could not provide the update. Try again later.")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw UpdateException("GitHub returned too many update redirects.")
    }
}
