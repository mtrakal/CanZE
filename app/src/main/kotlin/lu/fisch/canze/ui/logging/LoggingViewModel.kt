package lu.fisch.canze.ui.logging

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import lu.fisch.canze.domain.fieldlogging.FieldLoggingRepository
import lu.fisch.canze.domain.fieldlogging.LoggableField
import lu.fisch.canze.domain.fieldlogging.LoggedField
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the logging settings screen draws. */
@Immutable
data class LoggingState(
    /** The fields that can be added (spinner "Field"). */
    val fields: List<LoggableField> = emptyList(),
    val fieldIndex: Int = 0,
    /** The intervals in seconds (spinner "Interval", shown as "5 s"). */
    val intervals: List<Int> = LoggingViewModel.INTERVALS,
    val intervalIndex: Int = 0,
    val logged: List<LoggedField> = emptyList(),
)

sealed interface LoggingIntent {
    data class SelectField(val index: Int) : LoggingIntent

    data class SelectInterval(val index: Int) : LoggingIntent

    /** "Add": log the chosen field at the chosen interval. */
    data object Add : LoggingIntent

    /** "Delete" in a row of the list. */
    data class Delete(val sid: String) : LoggingIntent
}

/**
 * The data logger settings (was `LoggingActivity`): pick a field (speed or power) and an interval,
 * add it; the list shows the logged fields with a Delete button each.
 */
class LoggingViewModel(private val repository: FieldLoggingRepository) : MviViewModel<LoggingState, LoggingIntent, Nothing>() {

    private val mutableState = MutableStateFlow(
        LoggingState(fields = OFFERED.mapNotNull(repository::field), logged = repository.loggedFields()),
    )
    override val state: StateFlow<LoggingState> = mutableState.asStateFlow()

    override fun onIntent(intent: LoggingIntent) {
        when (intent) {
            is LoggingIntent.SelectField -> mutableState.update { it.copy(fieldIndex = intent.index) }
            is LoggingIntent.SelectInterval -> mutableState.update { it.copy(intervalIndex = intent.index) }
            LoggingIntent.Add -> add()
            is LoggingIntent.Delete -> delete(intent.sid)
        }
    }

    private fun delete(sid: String) {
        repository.remove(sid)
        refresh()
    }

    private fun add() {
        val current = state.value
        val field = current.fields.getOrNull(current.fieldIndex)
        val interval = current.intervals.getOrNull(current.intervalIndex)
        if (field != null && interval != null) repository.add(field.sid, interval)
        refresh()
    }

    private fun refresh() = mutableState.update { it.copy(logged = repository.loggedFields()) }

    companion object {
        /** Speed and power, as `LoggingActivity` offered them. */
        val OFFERED = listOf("5d7.0", "800.6109.24")

        /** 5 to 25 s in steps of 5, then 30 to 120 s in steps of 30. */
        val INTERVALS = listOf(5, 10, 15, 20, 25, 30, 60, 90, 120)
    }
}
