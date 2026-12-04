package com.gymdays.app.data.profile

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_PROFILE_NAME
import com.gymdays.app.data.seed.SeedFlagStore
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

val Context.profileStore by preferencesDataStore("profile", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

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

        val profile = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map(::read)

        suspend fun update(transform: (Profile) -> Profile) {
            store.edit { p ->
                val current = read(p)
                val next = transform(current)
                p[name] = next.displayName.trim().take(MAX_PROFILE_NAME)
                p[unit] = next.unit.name
                if (next.onboarded != current.onboarded) p[onboarded] = next.onboarded
                if (next.photoPath == null) p.remove(photo) else p[photo] = next.photoPath
                if (next.heightCm == null) p.remove(height) else p[height] = next.heightCm
                if (next.gymName == null) p.remove(gym) else p[gym] = next.gymName.take(MAX_NAME)
            }
        }

        /**
         * Backup restore: one DataStore edit that writes only the five profile fields.
         * `onboarded` and the built-in seed flag are deliberately left alone.
         */
        suspend fun restoreFields(
            displayName: String,
            photoPath: String?,
            heightCm: Int?,
            unit: WeightUnit,
            gymName: String?,
        ) {
            store.edit { p ->
                p[name] = displayName.trim().take(MAX_PROFILE_NAME)
                p[this.unit] = unit.name
                if (photoPath == null) p.remove(photo) else p[photo] = photoPath
                if (heightCm == null) p.remove(height) else p[height] = heightCm
                if (gymName == null) p.remove(gym) else p[gym] = gymName.take(MAX_NAME)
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
