package com.gymdays.app.data.update

import android.content.Context
import com.gymdays.app.BuildConfig
import com.gymdays.app.domain.compareVersions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.DigestOutputStream
import java.security.MessageDigest
import javax.inject.Inject

private const val LATEST_RELEASE = "https://api.github.com/repos/shikdershondhi/gym-days/releases/latest"
internal const val MAX_RELEASE_BYTES = 256 * 1024L
internal const val MAX_APK_BYTES = 100 * 1024 * 1024L
internal const val MAX_CHECKSUM_BYTES = 4 * 1024L
private const val MAX_NOTES_LENGTH = 1_000
private const val NO_INSTALLABLE_UPDATE = "No installable update found"

internal class UpdateException(
    message: String,
) : IOException(message)

internal data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkName: String,
    val apkUrl: String,
    val checksumUrl: String,
)

internal sealed interface UpdateResult {
    data object UpToDate : UpdateResult

    data class Available(
        val info: UpdateInfo,
    ) : UpdateResult

    data class Failed(
        val reason: String,
    ) : UpdateResult
}

internal class UpdateRepository(
    private val cacheDir: File,
    private val http: UpdateHttp,
    private val installedVersion: String,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(context.cacheDir, GitHubUpdateHttp(), BuildConfig.VERSION_NAME)

    suspend fun check(): UpdateResult =
        withContext(Dispatchers.IO) {
            try {
                val json = readText(LATEST_RELEASE, MAX_RELEASE_BYTES)
                parseRelease(json, installedVersion)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: UpdateException) {
                UpdateResult.Failed(failure.message.orEmpty())
            } catch (_: IOException) {
                UpdateResult.Failed("Could not check for updates. Try again.")
            } catch (_: IllegalArgumentException) {
                UpdateResult.Failed("GitHub returned invalid release information.")
            }
        }

    suspend fun download(
        info: UpdateInfo,
        progress: (Int?) -> Unit,
    ): File =
        withContext(Dispatchers.IO) {
            val checksum = readText(info.checksumUrl, MAX_CHECKSUM_BYTES)
            val expected = parseChecksum(checksum, info.apkName) ?: throw UpdateException("The update checksum is invalid.")
            val updates = File(cacheDir, "updates")
            Files.createDirectories(updates.toPath())
            // Stage outside the FileProvider path. Only publish the APK after verification.
            val partial = File.createTempFile("gym-days-", ".part", cacheDir)
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                http.get(info.apkUrl) { input, size ->
                    DigestOutputStream(partial.outputStream(), digest).use { output ->
                        input.readLimited(size, MAX_APK_BYTES) { buffer, count, total ->
                            output.write(buffer, 0, count)
                            progress(if (size > 0) (total * 100 / size).toInt() else null)
                        }
                    }
                }
                if (!MessageDigest.isEqual(digest.digest(), expected)) {
                    throw UpdateException("The downloaded APK did not match its checksum.")
                }
                currentCoroutineContext().ensureActive()
                val apk = File(updates, info.apkName)
                Files.move(partial.toPath(), apk.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                apk
            } finally {
                partial.delete()
            }
        }

    private suspend fun readText(
        url: String,
        limit: Long,
    ): String =
        http.get(url) { input, size ->
            val output = ByteArrayOutputStream()
            input.readLimited(size, limit) { buffer, count, _ -> output.write(buffer, 0, count) }
            output.toString(Charsets.UTF_8.name())
        }
}

private suspend fun InputStream.readLimited(
    size: Long,
    limit: Long,
    consume: (ByteArray, Int, Long) -> Unit,
) {
    if (size > limit) throw UpdateException("An update file exceeds the download size limit.")
    val coroutine = currentCoroutineContext()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        coroutine.ensureActive()
        val count = read(buffer)
        coroutine.ensureActive()
        if (count == -1) break
        total += count
        if (total > limit) throw UpdateException("An update file exceeds the download size limit.")
        if (size >= 0 && total > size) throw UpdateException("An update file did not match its declared size.")
        consume(buffer, count, total)
    }
    if (size >= 0 && total != size) throw UpdateException("An update file did not match its declared size.")
}

private val checksumLine = Regex("""([0-9a-fA-F]{64}) {2}([^\r\n]+)(?:\r?\n)?""")

internal fun parseChecksum(
    text: String,
    apkName: String,
): ByteArray? {
    val match = checksumLine.matchEntire(text) ?: return null
    if (match.groupValues[2] != apkName) return null
    return match.groupValues[1].hexToByteArray()
}

@Serializable
private data class Release(
    @SerialName("tag_name") val tag: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val body: String? = null,
    val assets: List<ReleaseAsset> = emptyList(),
)

@Serializable
private data class ReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
)

private val releaseJson = Json { ignoreUnknownKeys = true }

internal fun parseRelease(
    json: String,
    installedVersion: String,
): UpdateResult {
    val release = releaseJson.decodeFromString<Release>(json)
    if (release.draft || release.prerelease) return UpdateResult.Failed(NO_INSTALLABLE_UPDATE)
    val precedence =
        compareVersions(release.tag, installedVersion)
            ?: return UpdateResult.Failed("GitHub returned an invalid release version.")
    val apkName = "gym-days-${release.tag}.apk"
    val apk = release.assets.singleOrNull { it.name == apkName }
    val checksum = release.assets.singleOrNull { it.name == "$apkName.sha256" }
    if (apk == null || checksum == null) return UpdateResult.Failed(NO_INSTALLABLE_UPDATE)
    if (!isAllowedUpdateUrl(URI.create(apk.url)) || !isAllowedUpdateUrl(URI.create(checksum.url))) {
        return UpdateResult.Failed("GitHub returned an unsupported update URL.")
    }
    if (precedence <= 0) return UpdateResult.UpToDate

    val body = release.body.orEmpty().trim()
    val notes = if (body.length <= MAX_NOTES_LENGTH) body else "${body.take(MAX_NOTES_LENGTH).trimEnd()}…"
    return UpdateResult.Available(UpdateInfo(release.tag.removePrefix("v"), notes, apkName, apk.url, checksum.url))
}
