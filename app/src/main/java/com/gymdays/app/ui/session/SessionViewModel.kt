package com.gymdays.app.ui.session
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymdays.app.data.profile.ProfileRepository
import com.gymdays.app.data.repo.RoutineRepository
import com.gymdays.app.data.repo.SessionRepository
import com.gymdays.app.data.repo.SessionUi
import com.gymdays.app.domain.ParseResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class SessionViewModel
    @Inject
    constructor(
        args: SavedStateHandle,
        routines: RoutineRepository,
        private val sessions: SessionRepository,
        private val profile: ProfileRepository,
        clock: Clock,
    ) : ViewModel() {
        val unit = profile.profile.map { it.unit }
        private val openFailure = MutableStateFlow<String?>(null)
        val error = openFailure.asStateFlow()
        val ui =
            flow<SessionUi> {
                val dayId = requireNotNull(args.get<String>("dayId"))
                val date = LocalDate.parse(args.get<String>("date"))
                val active = requireNotNull(routines.observeActive().first())
                require(active.days.any { it.day.id == dayId })
                val id =
                    if (args.get<Boolean>("existingOnly") == true) {
                        requireNotNull(sessions.findSessionId(dayId, date))
                    } else {
                        sessions.startOrResume(active.routine.id, dayId, minOf(LocalDate.now(clock), date))
                    }
                emitAll(sessions.observeSession(id))
            }.catch { failure ->
                if (failure !is Exception || failure is kotlinx.coroutines.CancellationException) throw failure
                openFailure.value = "This workout could not be opened. Return to Today and select a workout again."
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

        suspend fun toggle(entryId: String) {
            val model = ui.value ?: return
            val entry =
                sessions
                    .observeSession(model.session.id)
                    .first()
                    .entries
                    .firstOrNull { it.entryId == entryId } ?: return
            sessions.setDone(entryId, !entry.done)
        }

        suspend fun submitWeight(
            entryId: String,
            text: String,
        ): String? = (sessions.setWeight(entryId, text, unit.first()) as? ParseResult.Error)?.message

        suspend fun setNote(
            entryId: String,
            text: String,
        ) = sessions.setEntryNote(entryId, text)

        suspend fun setSessionNote(text: String) {
            ui.value?.let { sessions.setSessionNote(it.session.id, text) }
        }

        suspend fun deleteSession(id: String) = sessions.deleteSession(id)

        suspend fun finish() {
            ui.value?.let { sessions.finish(it.session.id) }
        }
    }
