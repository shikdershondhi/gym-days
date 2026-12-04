package com.gymdays.app.data.library

import com.gymdays.app.data.db.entities.LibraryExerciseEntity
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.SAFE_ID
import com.gymdays.app.domain.ImageUrlPolicy
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class Record(
    val id: String,
    val name: String,
    val equipment: String? = null,
    val category: String? = null,
    val level: String? = null,
    val primaryMuscles: List<String> = emptyList(),
    val secondaryMuscles: List<String> = emptyList(),
    val instructions: List<String> = emptyList(),
    val images: List<String>,
)

internal object LibraryJson {
    private val json = Json { ignoreUnknownKeys = true }
    private val imagePath = Regex("""[A-Za-z0-9_\-()',.]+/\d+\.jpg""")

    fun parse(bytes: ByteArray): List<LibraryExerciseEntity> {
        val records = json.decodeFromString<List<Record>>(bytes.decodeToString(throwOnInvalidSequence = true))
        require(records.size in 100..5000 && records.distinctBy { it.id }.size == records.size)
        return records.map {
            require(SAFE_ID.matches(it.id) && it.name.isNotBlank() && it.name.length <= MAX_NAME)
            for (path in it.images) {
                require(imagePath.matches(path))
                ImageUrlPolicy.freeExerciseDbUrl(path)
            }
            LibraryExerciseEntity(
                it.id,
                it.name,
                it.equipment,
                it.category,
                it.level,
                it.primaryMuscles,
                it.secondaryMuscles,
                it.instructions,
                it.images,
            )
        }
    }
}
