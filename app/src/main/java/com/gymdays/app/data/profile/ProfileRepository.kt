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
import com.gymdays.app.data.io.ImageSanitizer
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_PROFILE_NAME
import com.gymdays.app.data.seed.SeedFlagStore
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.ThemeMode
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

val Context.profileStore by preferencesDataStore("profile", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

const val MAX_MEMBERSHIP_NUMBER = 40

data class Profile(
    val displayName: String,
    val photoPath: String?,
    val heightCm: Int?,
    val unit: WeightUnit,
    val gymName: String?,
    val onboarded: Boolean,
    val membershipNumber: String? = null,
    val membershipPhoto: String? = null,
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
        private val theme = stringPreferencesKey("theme_mode")
        private val membershipNumber = stringPreferencesKey("membership_number")
        private val membershipPhoto = stringPreferencesKey("membership_photo")
        private val photoLock = Mutex()

        private fun read(p: Preferences) =
            Profile(
                p[name].orEmpty(),
                p[photo],
                p[height],
                WeightUnit.entries.find { it.name == p[unit] } ?: WeightUnit.KG,
                p[gym],
                p[onboarded] ?: false,
                p[membershipNumber],
                p[membershipPhoto]?.takeIf(ImageUrlPolicy::isLocalPhoto),
            )

        private val preferences = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        val profile = preferences.map(::read).distinctUntilChanged()
        val themeMode =
            preferences
                .map { p -> ThemeMode.entries.find { it.name == p[theme] } ?: ThemeMode.SYSTEM }
                .distinctUntilChanged()

        suspend fun setThemeMode(mode: ThemeMode) {
            store.edit { it[theme] = mode.name }
        }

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
                val number =
                    next.membershipNumber
                        ?.trim()
                        ?.take(MAX_MEMBERSHIP_NUMBER)
                        ?.trimEnd()
                        ?.ifEmpty { null }
                if (number == null) p.remove(membershipNumber) else p[membershipNumber] = number
                val card = next.membershipPhoto?.takeIf(ImageUrlPolicy::isLocalPhoto)
                if (card == null) p.remove(membershipPhoto) else p[membershipPhoto] = card
            }
        }

        suspend fun setPhoto(
            filesDir: File,
            openImage: (() -> InputStream)?,
            membership: Boolean = false,
        ) = withContext(Dispatchers.IO) {
            withPhotoLock {
                // Once a file is written, commit the reference or roll back the file even if the caller leaves the screen.
                withContext(NonCancellable) {
                    replacePhoto(filesDir, openImage, membership)
                }
            }
        }

        internal suspend fun <T> withPhotoLock(action: suspend () -> T): T = photoLock.withLock { action() }

        private suspend fun replacePhoto(
            filesDir: File,
            openImage: (() -> InputStream)?,
            membership: Boolean,
        ) {
            val key = if (membership) membershipPhoto else photo
            val otherKey = if (membership) photo else membershipPhoto
            var ref: String? = null
            var old: String? = null
            try {
                if (openImage != null) {
                    val path = "media/${UUID.randomUUID()}.jpg"
                    openImage().use { stream ->
                        ImageSanitizer.sanitize(stream, File(filesDir, path)).getOrThrow()
                        ref = path
                    }
                }
                store.edit { p ->
                    old = p[key]?.takeUnless { it == p[otherKey] }
                    val next = ref
                    if (next == null) p.remove(key) else p[key] = next
                }
            } catch (failure: Throwable) {
                ref?.let { deleteLocal(filesDir, it) }
                throw failure
            }
            old?.let { deleteLocal(filesDir, it) }
        }

        private fun deleteLocal(
            filesDir: File,
            ref: String,
        ) {
            if (!ImageUrlPolicy.isLocalPhoto(ref)) return
            val file = File(filesDir, ref)
            val media = File(filesDir.canonicalFile, "media")
            if (file.canonicalFile.parentFile == media) file.delete()
        }

        /**
         * Backup restore: one DataStore edit that writes only the five profile fields.
         * Onboarding, seeding, theme and membership preferences are left alone.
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

        suspend fun deleteBodyWeight(value: BodyWeightEntity) = db.bodyWeightDao().delete(value)

        fun bodyWeights() = db.bodyWeightDao().observeAll()
    }
