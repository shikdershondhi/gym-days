package com.gymdays.app.data.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

class UpdateHttpTest {
    @Test
    fun allowsOnlyExactHttpsHosts() {
        listOf("github.com", "api.github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com").forEach {
            assertTrue(isAllowedUpdateUrl(URI("https://$it/file")))
        }
        listOf(
            "http://github.com/file",
            "https://github.com.evil.example/file",
            "https://evil.example/github.com",
            "https://github.com@evil.example/",
            "https://evil.example@github.com/",
            "https://github.com:8443/file",
            "https://github.com./file",
            "https://raw.githubusercontent.com/file",
            "//github.com/file",
        ).forEach {
            assertFalse(it, isAllowedUpdateUrl(URI(it)))
        }
    }

    @Test
    fun validatesRedirectsBeforeOpeningAnyConnectionToTheirTarget() {
        listOf("http://github.com/file", "https://evil.example/file", "//github.com.evil.example/file").forEach { redirect ->
            val attempts = mutableListOf<String>()
            val http =
                GitHubUpdateHttp { uri ->
                    attempts += uri.toString()
                    StubConnection(uri.toURL(), 302, redirect)
                }
            assertThrows(UpdateException::class.java) { runBlocking { http.get("https://github.com/source") { _, _ -> } } }
            assertEquals(listOf("https://github.com/source"), attempts)
        }
    }

    @Test
    fun followsAllowedAbsoluteAndRelativeRedirectsWithFixedUserAgent() {
        val attempts = mutableListOf<StubConnection>()
        val http =
            GitHubUpdateHttp { uri ->
                val connection =
                    when (uri.path) {
                        "/source" -> StubConnection(uri.toURL(), 302, "https://release-assets.githubusercontent.com/temporary")
                        "/temporary" -> StubConnection(uri.toURL(), 307, "/file")
                        "/file" -> StubConnection(uri.toURL(), 200)
                        else -> error("Unexpected redirect")
                    }
                attempts += connection
                connection
            }
        assertEquals("fixture", runBlocking { http.get("https://github.com/source") { input, _ -> input.reader().readText() } })
        assertEquals(3, attempts.size)
        attempts.forEach {
            assertFalse(it.instanceFollowRedirects)
            assertEquals("GymDays-UpdateCheck", it.getRequestProperty("User-Agent"))
            assertTrue(it.disconnected)
        }
    }

    @Test
    fun refusesUnboundedRedirectChains() {
        var attempts = 0
        val http =
            GitHubUpdateHttp { uri ->
                attempts++
                StubConnection(uri.toURL(), 302, "/again")
            }
        assertThrows(UpdateException::class.java) { runBlocking { http.get("https://github.com/source") { _, _ -> } } }
        assertEquals(6, attempts)
    }
}

private class StubConnection(
    url: URL,
    private val status: Int,
    private val location: String? = null,
) : HttpURLConnection(url) {
    var disconnected = false
        private set

    override fun getResponseCode() = status

    override fun getHeaderField(name: String) = if (name == "Location") location else null

    override fun getInputStream() = "fixture".byteInputStream()

    override fun disconnect() {
        disconnected = true
    }

    override fun usingProxy() = false

    override fun connect() = Unit
}
