package com.gymdays.app.data.io

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject

enum class ImportError(
    val message: String,
) {
    TOO_LARGE("This file is too big to be a Gym Days file."),
    NOT_GYMDAYS("This isn't a Gym Days file."),
    NEWER_VERSION("This file was made by a newer Gym Days. Update the app and try again."),
    CORRUPT("This file is damaged or incomplete."),
    INVALID_CONTENT("This file contains data Gym Days can't accept."),
}

sealed interface ReadResult {
    data class Routine(
        val manifest: Manifest,
        val file: RoutineFile,
        val mediaDir: File,
    ) : ReadResult

    data class Backup(
        val manifest: Manifest,
        val file: BackupFile,
        val mediaDir: File,
    ) : ReadResult

    data class Rejected(
        val reason: ImportError,
    ) : ReadResult
}

private const val MAX_ARCHIVE_BYTES = 25L * 1024 * 1024
private const val MAX_TOTAL_BYTES = 60L * 1024 * 1024
private const val MAX_ENTRY_BYTES = 10L * 1024 * 1024
private const val MAX_MANIFEST_BYTES = 64L * 1024
private const val MAX_ENTRIES = 500
private const val MAX_RATIO = 100

/** Real files nest about six levels deep; anything past this is hostile and is refused before any parser sees it. */
private const val MAX_JSON_DEPTH = 32

/** Ratio is only meaningful for entries big enough to matter; small ones are bounded by the size caps. */
private const val RATIO_FLOOR_BYTES = 1024L * 1024
private val ENTRY_NAME = Regex("manifest\\.json|routine\\.json|backup\\.json|media/[0-9a-f-]{36}\\.(?:jpg|png|webp)")

private class Reject(
    val error: ImportError,
) : Exception(error.message)

/** Fails with [ImportError.TOO_LARGE] once more than [limit] bytes have been pulled from the source. */
private class BoundedInputStream(
    source: InputStream,
    private val limit: Long,
) : FilterInputStream(source) {
    var count = 0L
        private set

    override fun read(): Int {
        val b = super.read()
        if (b >= 0) add(1)
        return b
    }

    override fun read(
        b: ByteArray,
        off: Int,
        len: Int,
    ): Int {
        val n = super.read(b, off, len)
        if (n > 0) add(n.toLong())
        return n
    }

    override fun skip(n: Long): Long {
        val skipped = super.skip(n)
        if (skipped > 0) add(skipped)
        return skipped
    }

    override fun markSupported() = false

    private fun add(n: Long) {
        count += n
        if (count > limit) throw Reject(ImportError.TOO_LARGE)
    }
}

/**
 * Reads an untrusted `.gymdays` archive. Never uses `ZipFile`: the stream is byte-counted, entry names are matched
 * against a fixed whitelist before any byte is written, and every size / ratio cap is enforced while inflating.
 * Media is staged (unmodified, never executed) under `workDir/media`; the caller sanitizes it before use.
 */
class GymDaysReader
    @Inject
    constructor() {
        private val json = Json { ignoreUnknownKeys = true }

        fun read(
            input: InputStream,
            workDir: File,
        ): ReadResult =
            try {
                parse(input, workDir)
            } catch (reject: Reject) {
                workDir.deleteRecursively()
                ReadResult.Rejected(reject.error)
            } catch (_: Exception) {
                workDir.deleteRecursively()
                ReadResult.Rejected(ImportError.CORRUPT)
            } catch (_: StackOverflowError) {
                // Pathologically nested JSON; nothing from the file is kept.
                workDir.deleteRecursively()
                ReadResult.Rejected(ImportError.CORRUPT)
            } catch (_: OutOfMemoryError) {
                workDir.deleteRecursively()
                ReadResult.Rejected(ImportError.TOO_LARGE)
            }

        private fun parse(
            input: InputStream,
            workDir: File,
        ): ReadResult {
            val mediaDir = File(workDir, "media").also { it.mkdirs() }
            val source = BoundedInputStream(input, MAX_ARCHIVE_BYTES)
            val texts = HashMap<String, String>()
            val media = HashSet<String>()
            drainEntries(source, mediaDir, texts, media)
            if (texts.values.any { !withinDepth(it) }) throw Reject(ImportError.CORRUPT)

            val manifestText = texts["manifest.json"] ?: throw Reject(ImportError.NOT_GYMDAYS)
            val manifest = parseManifest(manifestText)
            if (ImportValidator.validate(manifest).isNotEmpty()) throw Reject(ImportError.INVALID_CONTENT)
            val refs = HashSet<String>()
            val result =
                when (manifest.kind) {
                    Kind.routine -> {
                        if ("backup.json" in texts) throw Reject(ImportError.INVALID_CONTENT)
                        val file = ImportValidator.normalize(json.decodeFromString<RoutineFile>(body(texts, "routine.json")))
                        if (ImportValidator.validate(file).isNotEmpty()) throw Reject(ImportError.INVALID_CONTENT)
                        file.exercises.flatMapTo(refs) { it.imageRefs }
                        ReadResult.Routine(manifest, file, mediaDir)
                    }
                    Kind.backup -> {
                        if ("routine.json" in texts) throw Reject(ImportError.INVALID_CONTENT)
                        val file = ImportValidator.normalize(json.decodeFromString<BackupFile>(body(texts, "backup.json")))
                        if (ImportValidator.validate(file).isNotEmpty()) throw Reject(ImportError.INVALID_CONTENT)
                        file.exercises.flatMapTo(refs) { it.imageRefs }
                        file.profile.photoPath?.let(refs::add)
                        ReadResult.Backup(manifest, file, mediaDir)
                    }
                }
            if (refs.any { ImportValidator.isMediaRef(it) && it !in media }) throw Reject(ImportError.CORRUPT)
            return result
        }

        /** Linear scan that counts `[`/`{` nesting outside string literals. */
        private fun withinDepth(text: String): Boolean {
            var depth = 0
            var inString = false
            var escaped = false
            for (c in text) {
                if (inString) {
                    when {
                        escaped -> escaped = false
                        c == '\\' -> escaped = true
                        c == '"' -> inString = false
                    }
                } else {
                    when (c) {
                        '"' -> inString = true
                        '[', '{' -> if (++depth > MAX_JSON_DEPTH) return false
                        ']', '}' -> depth--
                    }
                }
            }
            return true
        }

        private fun body(
            texts: Map<String, String>,
            name: String,
        ) = texts[name] ?: throw Reject(ImportError.CORRUPT)

        private fun parseManifest(text: String): Manifest {
            val root: JsonObject = json.parseToJsonElement(text).jsonObject
            if (root["format"]?.jsonPrimitive?.content != FORMAT) throw Reject(ImportError.NOT_GYMDAYS)
            val version = root["formatVersion"]?.jsonPrimitive?.intOrNull ?: throw Reject(ImportError.CORRUPT)
            if (version > FORMAT_VERSION) throw Reject(ImportError.NEWER_VERSION)
            if (version < 1) throw Reject(ImportError.CORRUPT)
            return json.decodeFromString<Manifest>(text)
        }

        /** Walks every zip entry, stages media on disk and JSON in memory, then drains the rest of the stream under the cap. */
        private fun drainEntries(
            source: BoundedInputStream,
            mediaDir: File,
            texts: MutableMap<String, String>,
            media: MutableSet<String>,
        ) {
            val seen = HashSet<String>()
            var total = 0L
            val buffer = ByteArray(8192)
            ZipInputStream(source).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (seen.size >= MAX_ENTRIES) throw Reject(ImportError.TOO_LARGE)
                    val name = entry.name
                    if (entry.isDirectory || !ENTRY_NAME.matches(name) || !seen.add(name)) throw Reject(ImportError.INVALID_CONTENT)
                    val limit = if (name == "manifest.json") MAX_MANIFEST_BYTES else MAX_ENTRY_BYTES
                    val target = if (name.startsWith("media/")) File(mediaDir, name.removePrefix("media/")) else null
                    val bytes = if (target == null) ByteArrayOutputStream() else null
                    val startCount = source.count
                    var size = 0L
                    (target?.outputStream() ?: bytes!!).use { sink ->
                        while (true) {
                            val n = zip.read(buffer)
                            if (n < 0) break
                            size += n
                            total += n
                            if (size > limit || total > MAX_TOTAL_BYTES) throw Reject(ImportError.TOO_LARGE)
                            sink.write(buffer, 0, n)
                        }
                    }
                    val compressed = entry.compressedSize.takeIf { it >= 0 } ?: (source.count - startCount)
                    if (size > RATIO_FLOOR_BYTES && size > MAX_RATIO * maxOf(compressed, 1L)) throw Reject(ImportError.TOO_LARGE)
                    if (target != null) media += name else texts[name] = String(bytes!!.toByteArray(), Charsets.UTF_8)
                }
                while (source.read(buffer) >= 0) {
                    // Anything after the last entry still counts against the archive cap.
                }
            }
        }
    }
