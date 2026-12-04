package com.gymdays.app.ui.routines

import com.gymdays.app.data.repo.RepoFixture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RoutinesViewModelTest : RepoFixture() {
    private val vm = RoutinesViewModel(routines)

    @Test fun createThenEditName() =
        runBlocking {
            val id = vm.create("Second")
            vm.rename(id, "Edited")
            assertEquals(
                "Edited",
                routines
                    .observe(id)
                    .first()
                    ?.routine
                    ?.name,
            )
        }

    @Test fun deleteRequiresConfirm() =
        runBlocking {
            val inactive = routines.create("Second")
            val item = routines.observe(inactive).first()!!.routine
            vm.requestDelete(item)
            vm.cancelDelete()
            vm.confirmDelete()
            assertNotNull(routines.observe(inactive).first())
            vm.requestDelete(item)
            vm.confirmDelete()
            assertNull(routines.observe(inactive).first())
        }

    @Test fun confirmRejectsRoutineActivatedWhileDialogWasOpen() =
        runBlocking {
            val inactive = routines.create("Second")
            vm.requestDelete(routines.observe(inactive).first()!!.routine)
            routines.setActive(inactive)
            assertFalse(vm.confirmDelete())
            assertNull(vm.pendingDelete.value)
            assertEquals(
                inactive,
                routines
                    .observeActive()
                    .first()
                    ?.routine
                    ?.id,
            )
        }

    @Test fun duplicateAppearsInList() =
        runBlocking {
            vm.duplicate(routine)
            assertEquals(2, vm.cards.first().size)
        }
}
