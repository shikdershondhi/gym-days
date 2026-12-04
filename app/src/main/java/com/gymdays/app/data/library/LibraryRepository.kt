package com.gymdays.app.data.library

import com.gymdays.app.data.db.dao.LibraryDao
import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import com.gymdays.app.data.seed.AssetReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface RefreshResult {
    data class Updated(
        val count: Int,
    ) : RefreshResult

    data class Failed(
        val reason: String,
    ) : RefreshResult
}

fun interface LibraryFetcher {
    suspend fun fetch(): ByteArray
}

internal object UpstreamLibraryFetcher : LibraryFetcher {
    override suspend fun fetch(): ByteArray =
        suspendCancellableCoroutine { continuation ->
            val connection =
                URL(
                    "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json",
                ).openConnection() as HttpURLConnection
            continuation.invokeOnCancellation {
                Dispatchers.IO.dispatch(
                    kotlin.coroutines.EmptyCoroutineContext,
                    Runnable { connection.disconnect() },
                )
            }
            Dispatchers.IO.dispatch(
                continuation.context,
                Runnable {
                    if (!continuation.isActive) return@Runnable
                    try {
                        connection.connectTimeout = 15_000
                        connection.readTimeout = 15_000
                        connection.instanceFollowRedirects = false
                        require(connection.responseCode == 200)
                        val bytes =
                            connection.inputStream.use { stream ->
                                val output = ByteArrayOutputStream()
                                val buffer = ByteArray(8192)
                                while (true) {
                                    val count = stream.read(buffer)
                                    if (count < 0) break
                                    require(output.size() + count <= 5_000_000)
                                    output.write(buffer, 0, count)
                                }
                                output.toByteArray()
                            }
                        continuation.resume(bytes)
                    } catch (e: Exception) {
                        continuation.resumeWithException(e)
                    } finally {
                        connection.disconnect()
                    }
                },
            )
        }
}

@Singleton
class LibraryRepository
    @Inject
    constructor(
        private val dao: LibraryDao,
        private val assets: AssetReader,
        private val fetcher: LibraryFetcher,
    ) {
        private val mutex = Mutex()
        private val words = Regex("""[\p{L}\p{N}]+""")
        private val operators = setOf("AND", "OR", "NOT", "NEAR")

        suspend fun ensureLoaded(): RefreshResult =
            mutex.withLock {
                val count = dao.count()
                if (count > 0) RefreshResult.Updated(count) else replace { assets.open("library/exercises.json").use { it.readBytes() } }
            }

        suspend fun refresh(): RefreshResult =
            withTimeoutOrNull(60_000L) { mutex.withLock { replace { fetcher.fetch() } } }
                ?: RefreshResult.Failed("Exercise library refresh timed out. Try again.")

        private suspend fun replace(read: suspend () -> ByteArray): RefreshResult =
            withContext(Dispatchers.IO) {
                try {
                    val entries = LibraryJson.parse(read())
                    dao.replaceAll(entries)
                    RefreshResult.Updated(entries.size)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    RefreshResult.Failed(e.message ?: "Unable to load exercise library")
                }
            }

        suspend fun byId(id: String) = dao.byId(id)

        suspend fun search(
            query: String,
            muscle: String? = null,
            equipment: String? = null,
        ): List<LibraryExerciseEntity> {
            val match =
                words
                    .findAll(query)
                    .map { it.value }
                    .filter { it.uppercase() !in operators }
                    .joinToString(" ") { "$it*" }
            val candidates = if (match.isEmpty()) dao.sorted() else dao.search(match, 5000)
            return candidates
                .asSequence()
                .filter {
                    (equipment == null || equipment == it.equipment) &&
                        (muscle == null || muscle in it.primaryMuscles || muscle in it.secondaryMuscles)
                }.take(50)
                .toList()
        }
    }
