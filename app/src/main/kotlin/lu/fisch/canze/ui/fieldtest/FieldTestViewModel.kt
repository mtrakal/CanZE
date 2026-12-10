package lu.fisch.canze.ui.fieldtest

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.fieldtest.FieldTestValue
import lu.fisch.canze.domain.fieldtest.ObserveFieldTestUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** A field line: the text above the bar ("" before the first value) and the bar (of -2048…2048). */
@Immutable
data class FieldTestLine(val text: String = "", val progress: Int = 0)

/** Everything the field test draws. */
@Immutable
data class FieldTestState(val lines: List<FieldTestLine> = List(ObserveFieldTestUseCase.FIELDS.size) { FieldTestLine() })

/** The field test has no user actions. */
sealed interface FieldTestIntent

sealed interface FieldTestEffect

/** `FieldTestActivity`; [reduction] is the gearbox reduction (`CarInfo.REDUCTION`). */
class FieldTestViewModel(observeFieldTest: ObserveFieldTestUseCase, reduction: Double) : MviViewModel<FieldTestState, FieldTestIntent, FieldTestEffect>() {

    override val state: StateFlow<FieldTestState> = observeFieldTest()
        .map { stateOf(it, reduction) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FieldTestState())

    override fun onIntent(intent: FieldTestIntent) = Unit

    companion object {
        /** The bars' `android:min` / `android:max`. */
        const val MIN = -2048
        const val MAX = 2048

        /** As `FieldTestActivity.onFieldUpdateEvent`. */
        fun stateOf(values: List<FieldTestValue>, reduction: Double) = FieldTestState(values.map { lineOf(it, reduction) })

        fun lineOf(field: FieldTestValue, reduction: Double): FieldTestLine {
            val value = field.value ?: return FieldTestLine()
            val info = field.info
            // the field's name, value with its decimals, unit, and a line break (an empty second line)
            val text = String.format(Locale.getDefault(), "%s:%." + (info?.decimals ?: 0) + "f%s\n", info?.name, value, info?.unit.orEmpty())
            val bar = if (field.sid in ObserveFieldTestUseCase.MOTOR_TORQUES) value * reduction else value
            return FieldTestLine(text, bar.toInt())
        }
    }
}
