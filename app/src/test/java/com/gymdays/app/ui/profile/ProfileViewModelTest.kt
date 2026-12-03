package com.gymdays.app.ui.profile

import com.gymdays.app.data.io.TestProfile
import com.gymdays.app.data.repo.RepoFixture
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.robolectric.RuntimeEnvironment

class ProfileViewModelTest : RepoFixture() {
    @get:Rule val folder = TemporaryFolder()
    private val profile by lazy { TestProfile(folder.root, db) }
    private val context: android.content.Context get() = RuntimeEnvironment.getApplication()

    @After fun closeProfile() = profile.close()

    private val vm get() = ProfileViewModel(profile.repo, context, clock)

    @Test fun unitSwitchPersists() =
        runBlocking {
            vm.setUnit(WeightUnit.LB)
            assertEquals(
                WeightUnit.LB,
                profile.repo.profile
                    .first()
                    .unit,
            )
        }

    @Test fun bodyWeightOutOfRangeRejected() =
        runBlocking {
            assertEquals("Enter 44.10 to 881.84 lb", vm.log("44", WeightUnit.LB))
            assertEquals(
                0,
                profile.repo
                    .bodyWeights()
                    .first()
                    .size,
            )
        }
}
