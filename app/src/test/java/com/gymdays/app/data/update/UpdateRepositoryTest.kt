package com.gymdays.app.data.update

import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.InputStream
import java.security.MessageDigest

private const val LATEST = "https://api.github.com/repos/shikdershondhi/gym-days/releases/latest"
private const val APK_NAME = "gym-days-v2.0.0.apk"
private const val APK_URL = "https://github.com/example/example/releases/download/v2.0.0/$APK_NAME"
private const val CHECKSUM_URL = "$APK_URL.sha256"
private val updateInfo = UpdateInfo("2.0.0", "Synthetic release notes", APK_NAME, APK_URL, CHECKSUM_URL)
private val fakeApk = "Synthetic APK bytes".toByteArray()
private val fakeApkHash = MessageDigest.getInstance("SHA-256").digest(fakeApk).toHexString()
private val fixture =
    """
    {
      "tag_name": "v2.0.0",
      "draft": false,
      "prerelease": false,
      "body": "Synthetic release notes",
      "assets": [
        {"name": "$APK_NAME", "browser_download_url": "$APK_URL", "size": 19},
        {"name": "$APK_NAME.sha256", "browser_download_url": "$CHECKSUM_URL"}
      ],
      "ignored_field": "ignored"
    }
    """.trimIndent()

class UpdateRepositoryTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun parsesAvailableReleaseAndTruncatesNotes() {
        assertEquals(UpdateResult.Available(updateInfo), parseRelease(fixture, "1.1.0"))
        val longNotes = "a".repeat(2_000)
        val result = parseRelease(fixture.replace(updateInfo.notes, longNotes), "1.1.0") as UpdateResult.Available
        assertEquals("a".repeat(1_000) + "…", result.info.notes)
    }

    @Test
    fun ignoresDraftAndPrereleaseAndRequiresTheExactAssetPair() {
        val ignoredReleases =
            listOf(
                fixture.replace("\"draft\": false", "\"draft\": true"),
                fixture.replace("\"prerelease\": false", "\"prerelease\": true"),
                fixture.replace("\"name\": \"$APK_NAME.sha256\"", "\"name\": \"different.sha256\""),
                fixture.replace("\"name\": \"$APK_NAME\"", "\"name\": \"different.apk\""),
                """{"tag_name":"v2.0.0","assets":[]}""",
            )
        ignoredReleases.forEach {
            assertEquals(UpdateResult.Failed("No installable update found"), parseRelease(it, "1.1.0"))
        }
    }

    @Test
    fun comparesReleaseWithInstalledVersionAndRejectsInvalidMetadata() {
        assertEquals(UpdateResult.UpToDate, parseRelease(fixture, "2.0.0"))
        assertEquals(UpdateResult.UpToDate, parseRelease(fixture, "3.0.0"))
        val malformed = fixture.replace("\"v2.0.0\"", "\"v2.0\"")
        assertTrue(parseRelease(malformed, "1.1.0") is UpdateResult.Failed)
        val unsafeUrl = fixture.replace(APK_URL, "https://github.com.evil.example/update.apk")
        assertTrue(parseRelease(unsafeUrl, "1.1.0") is UpdateResult.Failed)
    }

    @Test
    fun checkRequestsLatestReleaseAndHandlesInvalidJson() {
        val good = FakeHttp(mapOf(LATEST to Response(fixture)))
        assertEquals(UpdateResult.Available(updateInfo), runBlocking { repository(good).check() })
        assertEquals(listOf(LATEST), good.requests)
        val bad = FakeHttp(mapOf(LATEST to Response("invalid json")))
        assertTrue(runBlocking { repository(bad).check() } is UpdateResult.Failed)
    }

    @Test
    fun checkEnforcesDeclaredAndStreamedJsonSize() {
        val declared = Response(MAX_RELEASE_BYTES + 1, ::unreadableStream)
        val streamed = Response(" ".repeat(MAX_RELEASE_BYTES.toInt() + 1), length = -1)
        listOf(declared, streamed).forEach { response ->
            val http = FakeHttp(mapOf(LATEST to response))
            assertEquals(
                UpdateResult.Failed("An update file exceeds the download size limit."),
                runBlocking { repository(http).check() },
            )
        }
    }

    @Test
    fun parsesWorkflowChecksumWithExactFilenameAndSingleDigest() {
        val line = "$fakeApkHash  $APK_NAME\n"
        assertEquals(fakeApkHash, parseChecksum(line, APK_NAME)?.toHexString())
        assertNull(parseChecksum("$fakeApkHash  wrong.apk\n", APK_NAME))
        assertNull(parseChecksum("$fakeApkHash $APK_NAME\n", APK_NAME))
        assertNull(parseChecksum("not-hex  $APK_NAME\n", APK_NAME))
        assertNull(parseChecksum(line + line, APK_NAME))
    }

    @Test
    fun exposesVerifiedApkAndReportsProgress() {
        val http = downloadHttp()
        val progress = mutableListOf<Int?>()
        val file = runBlocking { repository(http).download(updateInfo) { progress += it } }
        assertEquals(temp.root.resolve("updates/$APK_NAME"), file)
        assertArrayEquals(fakeApk, file.readBytes())
        assertEquals(
            listOf(file),
            temp.root
                .walk()
                .filter { it.isFile }
                .toList(),
        )
        assertEquals(100, progress.last())
        assertEquals(listOf(CHECKSUM_URL, APK_URL), http.requests)
    }

    @Test
    fun mismatchedChecksumAndIncompleteDownloadLeaveNoFile() {
        assertDownloadRejected(downloadHttp(checksum = Response("${"0".repeat(64)}  $APK_NAME\n")))
        assertDownloadRejected(downloadHttp(apk = Response("truncated", length = 50)))
    }

    @Test
    fun invalidOrOversizedChecksumStopsBeforeApkRequest() {
        val checksums = listOf(Response("invalid checksum"), Response(" ".repeat(MAX_CHECKSUM_BYTES.toInt() + 1), length = -1))
        checksums.forEach {
            val http = downloadHttp(checksum = it)
            assertDownloadRejected(http)
            assertEquals(listOf(CHECKSUM_URL), http.requests)
        }
    }

    @Test
    fun downloadEnforcesDeclaredAndStreamedApkSize() {
        val declared = Response(MAX_APK_BYTES + 1, ::unreadableStream)
        val streamed = Response(-1) { zeroStream(MAX_APK_BYTES + 1) }
        listOf(declared, streamed).forEach { apk ->
            val failure = assertDownloadRejected(downloadHttp(apk = apk))
            assertEquals("An update file exceeds the download size limit.", failure.message)
        }
    }

    @Test
    fun cancellationRemovesPartiallyWrittenFile() {
        runBlocking {
            val download =
                launch {
                    val job = coroutineContext.job
                    repository(downloadHttp()).download(updateInfo) { job.cancel() }
                    error("Cancelled download returned an APK")
                }
            download.join()
            assertTrue(download.isCancelled)
        }
        assertNoFiles()
    }

    private fun repository(http: FakeHttp) = UpdateRepository(temp.root, http, "1.1.0")

    private fun assertDownloadRejected(http: FakeHttp): UpdateException {
        val failure =
            assertThrows(UpdateException::class.java) {
                runBlocking { repository(http).download(updateInfo) {} }
            }
        assertNoFiles()
        return failure
    }

    private fun assertNoFiles() {
        assertFalse(temp.root.walk().any { it.isFile })
    }

    private fun downloadHttp(
        checksum: Response = Response("$fakeApkHash  $APK_NAME\n"),
        apk: Response = Response(fakeApk.size.toLong()) { fakeApk.inputStream() },
    ) = FakeHttp(mapOf(CHECKSUM_URL to checksum, APK_URL to apk))
}

private class Response(
    val length: Long,
    val stream: () -> InputStream,
) {
    constructor(text: String, length: Long = text.toByteArray().size.toLong()) : this(length, { text.byteInputStream() })
}

private class FakeHttp(
    private val responses: Map<String, Response>,
) : UpdateHttp {
    val requests = mutableListOf<String>()

    override suspend fun <T> get(
        url: String,
        read: suspend (InputStream, Long) -> T,
    ): T {
        requests += url
        val response = responses.getValue(url)
        return response.stream().use { read(it, response.length) }
    }
}

private fun zeroStream(size: Long): InputStream =
    object : InputStream() {
        var remaining = size

        override fun read(): Int = error("Read in chunks")

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int {
            if (remaining == 0L) return -1
            val count = minOf(length.toLong(), remaining).toInt()
            remaining -= count
            return count
        }
    }

private fun unreadableStream(): InputStream =
    object : InputStream() {
        override fun read(): Int = error("Declared oversize should be rejected before reading")
    }
