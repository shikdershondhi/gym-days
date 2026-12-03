package com.gymdays.app.data.io

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.gymdays.app.data.db.GymDaysDatabase
import com.gymdays.app.data.profile.ProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import java.io.File

/**
 * A profile store private to one test. `Context.profileStore` is a process-wide singleton, so tests that change the
 * unit, photo or flags through it would leak into every later test in the same JVM.
 */
class TestProfile(
    folder: File,
    db: GymDaysDatabase,
) {
    private val job = Job()
    val repo =
        ProfileRepository(
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { File(folder, "profile.preferences_pb") },
            db,
        )

    fun close() = job.cancel()
}
