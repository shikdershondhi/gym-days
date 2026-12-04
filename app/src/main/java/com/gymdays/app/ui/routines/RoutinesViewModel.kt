package com.gymdays.app.ui.routines

import androidx.lifecycle.ViewModel
import com.gymdays.app.data.db.entities.RoutineEntity
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.repo.RoutineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class RoutinesViewModel
    @Inject
    constructor(
        private val repo: RoutineRepository,
    ) : ViewModel() {
        val cards =
            repo.observeAll().flatMapLatest { items ->
                if (items.isEmpty()) flowOf(emptyList()) else combine(items.map { repo.observe(it.id) }) { rows -> rows.filterNotNull() }
            }
        private val deletion = MutableStateFlow<RoutineEntity?>(null)
        val pendingDelete = deletion.asStateFlow()

        suspend fun create(name: String): String {
            require(name.isNotBlank() && name.length <= MAX_NAME)
            return repo.create(name.trim())
        }

        suspend fun rename(
            id: String,
            name: String,
        ) {
            require(name.isNotBlank() && name.length <= MAX_NAME)
            repo.rename(id, name.trim())
        }

        suspend fun duplicate(id: String) = repo.duplicate(id)

        suspend fun setActive(id: String) = repo.setActive(id)

        fun requestDelete(item: RoutineEntity) {
            if (!item.isActive) deletion.value = item
        }

        fun cancelDelete() {
            deletion.value = null
        }

        suspend fun confirmDelete(): Boolean {
            val item = deletion.value ?: return true
            cancelDelete()
            return repo.delete(item.id)
        }
    }
