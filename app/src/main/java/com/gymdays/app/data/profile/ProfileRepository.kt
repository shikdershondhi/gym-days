package com.gymdays.app.data.profile

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.data.seed.SeedFlagStore
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

val Context.profileStore by preferencesDataStore("profile")

data class Profile(
    val displayName: String,
    val photoPath: String?,
    val heightCm: Int?,
    val unit: WeightUnit,
    val gymName: String?,
    val onboarded: Boolean,
)

@Singleton
class ProfileRepository
    @Inject
    constructor(
        private val store: DataStore<Preferences>,
        private val db: GymDaysDatabase,
    ) : SeedFlagStore {
        private val name = stringPreferencesKey("name")
        private val photo = stringPreferencesKey("photo")
        private val height = intPreferencesKey("height")
        private val unit = stringPreferencesKey("unit")
        private val gym = stringPreferencesKey("gym")
        private val onboarded = booleanPreferencesKey("onboarded")
        private val seeded = booleanPreferencesKey("builtin_seeded_v1")

        private fun read(p: Preferences) =
            Profile(
                p[name].orEmpty(),
                p[photo],
                p[height],
                WeightUnit.entries.find { it.name == p[unit] } ?: WeightUnit.KG,
                p[gym],
                p[onboarded] ?: false,
            )

        val profile = store.data.map(::read)

        suspend fun update(transform: (Profile) -> Profile) {
            store.edit { p ->
                val next = transform(read(p))
                p[name] = next.displayName.trim().take(40)
                p[unit] = next.unit.name
                p[onboarded] = next.onboarded
                if (next.photoPath == null) p.remove(photo) else p[photo] = next.photoPath
                if (next.heightCm == null) p.remove(height) else p[height] = next.heightCm
                if (next.gymName == null) p.remove(gym) else p[gym] = next.gymName
            }
        }

        override suspend fun isSeeded() = store.data.first()[seeded] ?: false

        override suspend fun markSeeded() {
            store.edit { it[seeded] = true }
        }

        suspend fun logBodyWeight(
            date: LocalDate,
            kg: Double,
        ) = db.bodyWeightDao().upsert(BodyWeightEntity(date, kg))

        fun bodyWeights() = db.bodyWeightDao().observeAll()
    }
