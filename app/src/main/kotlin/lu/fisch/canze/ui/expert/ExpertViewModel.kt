package lu.fisch.canze.ui.expert

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertBackups
import lu.fisch.canze.domain.expert.ExpertConfigUseCase
import lu.fisch.canze.domain.expert.ExpertField
import lu.fisch.canze.domain.expert.ExpertFunction
import lu.fisch.canze.domain.expert.ExpertFunctions
import lu.fisch.canze.domain.expert.ExpertResult
import lu.fisch.canze.ui.mvi.MviViewModel

/** What the last action of a card (or of the backups) did. */
@Immutable
sealed interface ExpertStatus {
    data object Idle : ExpertStatus

    data object Busy : ExpertStatus

    data object Read : ExpertStatus

    data object Written : ExpertStatus

    /** The record already had the values: nothing was written. */
    data object Unchanged : ExpertStatus

    data object Restored : ExpertStatus

    data class Failed(val reason: String) : ExpertStatus
}

/** One function of the expert mode: its record as last read (null before) and the values picked since. */
@Immutable
data class ExpertCard(
    val function: ExpertFunction,
    /** The function was checked for the car of the settings. */
    val supported: Boolean,
    val record: List<Int>? = null,
    val edits: Map<String, Int> = emptyMap(),
    val status: ExpertStatus = ExpertStatus.Idle,
    /** The version of the ECU, read with the record; null if it did not tell. */
    val ident: EcuIdent? = null,
    /** The version was asked for (with the first read). */
    val identified: Boolean = false,
) {
    /** The ECU is a version the layout was checked for. */
    val verified: Boolean get() = function.verified(ident)

    /** Read, changed and no unknown value: the picked values may be written. */
    val canWrite: Boolean get() = record != null && changes.isNotEmpty() && unknownFields.isEmpty()

    /** Settings whose value read is none of their options: the layout is likely another one, nothing may be written. */
    val unknownFields: List<ExpertField>
        get() = function.fields.filter { field ->
            val value = current(field)
            field.writable && field.options.isNotEmpty() && value != null && field.options.none { it.value == value }
        }

    /** The value of [field] as read, null before the first read. */
    fun current(field: ExpertField): Int? = record?.let(field.bits::read)

    /** The value shown: the picked one, else the one read. */
    fun value(field: ExpertField): Int? = edits[field.key] ?: current(field)

    /** The picked values that differ from the record. */
    val changes: Map<String, Int>
        get() = function.fields.filter { it.key in edits && edits[it.key] != current(it) }.associate { it.key to edits.getValue(it.key) }
}

/** A write waiting for the user's confirmation. */
@Immutable
sealed interface PendingWrite {
    data class Function(val key: String) : PendingWrite

    data class Restore(val backup: ExpertBackup) : PendingWrite
}

@Immutable
data class ExpertState(
    val cards: List<ExpertCard> = emptyList(),
    val backups: List<ExpertBackup> = emptyList(),
    val backupStatus: ExpertStatus = ExpertStatus.Idle,
    val pending: PendingWrite? = null,
    /** A write just went through: the user says whether the car is fine or the backup goes back. */
    val review: ExpertBackup? = null,
) {
    /** Something is being read or written: the buttons wait. */
    val busy: Boolean get() = backupStatus == ExpertStatus.Busy || cards.any { it.status == ExpertStatus.Busy }
}

sealed interface ExpertIntent {
    data class Read(val function: String) : ExpertIntent

    data class Pick(val function: String, val field: String, val value: Int) : ExpertIntent

    data class Preset(val function: String, val preset: String) : ExpertIntent

    /** Asks to write the picked values (confirmed with [Confirm]). */
    data class Write(val function: String) : ExpertIntent

    /** Asks to write a backup back (confirmed with [Confirm]). */
    data class Restore(val backup: ExpertBackup) : ExpertIntent

    data object Confirm : ExpertIntent

    data object Cancel : ExpertIntent

    /** After a write: everything works, keep it. */
    data object Keep : ExpertIntent

    /** After a write: something is wrong, write the backup back at once. */
    data object Revert : ExpertIntent
}

/** The expert mode has no one-off effects; every outcome is in the state. */
sealed interface ExpertEffect

/**
 * The expert mode: reads and writes the records of [ExpertFunctions] through [config] on [dispatchers].
 * Every write and restore waits for a confirmation; after a write the user is asked whether to keep
 * it or to write the backup back. One action runs at a time.
 */
class ExpertViewModel(
    private val config: ExpertConfigUseCase,
    private val backups: ExpertBackups,
    car: Car,
    functions: List<ExpertFunction> = ExpertFunctions.all,
    private val dispatchers: DispatcherProvider,
) : MviViewModel<ExpertState, ExpertIntent, ExpertEffect>() {

    private val mutableState = MutableStateFlow(ExpertState(cards = functions.map { ExpertCard(it, supported = car in it.cars) }))
    override val state: StateFlow<ExpertState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatchers.io) { refreshBackups() }
    }

    override fun onIntent(intent: ExpertIntent) {
        val busy = mutableState.value.busy
        when (intent) {
            is ExpertIntent.Read -> if (!busy) run(intent.function, identify = true) { config.read(it.function) }

            is ExpertIntent.Pick -> card(intent.function) { card ->
                val writable = card.function.fields.any { it.key == intent.field && it.writable }
                if (writable) card.copy(edits = card.edits + (intent.field to intent.value)) else card
            }

            is ExpertIntent.Preset -> preset(intent.function, intent.preset, busy)

            is ExpertIntent.Write -> {
                val card = find(intent.function)
                if (!busy && card?.canWrite == true) {
                    mutableState.update { it.copy(pending = PendingWrite.Function(intent.function)) }
                }
            }

            is ExpertIntent.Restore -> if (!busy) mutableState.update { it.copy(pending = PendingWrite.Restore(intent.backup)) }

            ExpertIntent.Confirm -> confirm()

            ExpertIntent.Cancel -> mutableState.update { it.copy(pending = null) }

            ExpertIntent.Keep -> mutableState.update { it.copy(review = null) }

            ExpertIntent.Revert -> {
                val backup = mutableState.value.review
                mutableState.update { it.copy(review = null) }
                if (backup != null && !busy) restore(backup)
            }
        }
    }

    /** Picks the values of a preset; one with [ExpertPreset.fromDid] reads them from the ECU first. */
    private fun preset(key: String, presetKey: String, busy: Boolean) {
        val current = find(key)
        val preset = current?.function?.presets?.firstOrNull { it.key == presetKey }
        val from = preset?.fromDid
        when {
            preset == null -> Unit
            from == null -> card(key) { it.copy(edits = it.edits + preset.values) }
            !busy -> readPreset(current, from)
        }
    }

    private fun readPreset(current: ExpertCard, did: String) {
        val key = current.function.key
        card(key) { it.copy(status = ExpertStatus.Busy) }
        viewModelScope.launch(dispatchers.io) {
            val result = config.readOther(current.function, did)
            card(key) {
                when (result) {
                    is ExpertResult.Failed -> it.copy(status = ExpertStatus.Failed(result.reason))

                    is ExpertResult.Done -> it.copy(
                        edits = it.edits + it.function.fields.filter { f -> f.writable }.associate { f -> f.key to f.bits.read(result.record) },
                        status = ExpertStatus.Idle,
                    )
                }
            }
        }
    }

    private fun confirm() {
        val pending = mutableState.value.pending ?: return
        mutableState.update { it.copy(pending = null) }
        when (pending) {
            is PendingWrite.Function -> {
                val changes = find(pending.key)?.changes.orEmpty()
                run(pending.key) { config.write(it.function, changes) }
            }

            is PendingWrite.Restore -> restore(pending.backup)
        }
    }

    /** Runs [action] for the card of [key] and shows its outcome there; with [identify] it asks the ECU version first. */
    private fun run(key: String, identify: Boolean = false, action: suspend (ExpertCard) -> ExpertResult) {
        val card = find(key) ?: return
        val writing = card.changes.isNotEmpty()
        card(key) { it.copy(status = ExpertStatus.Busy) }
        viewModelScope.launch(dispatchers.io) {
            val ident = if (identify) config.identify(card.function.ecu) else card.ident
            val result = action(card)
            card(key) {
                val identifiedCard = it.copy(ident = ident, identified = it.identified || identify)
                when (result) {
                    is ExpertResult.Failed -> identifiedCard.copy(status = ExpertStatus.Failed(result.reason))
                    is ExpertResult.Done -> identifiedCard.copy(record = result.record, edits = emptyMap(), status = doneStatus(it, writing, result.record))
                }
            }
            if (result is ExpertResult.Done && result.backup != null) mutableState.update { it.copy(review = result.backup) }
            refreshBackups()
        }
    }

    private fun doneStatus(card: ExpertCard, writing: Boolean, record: List<Int>) = when {
        !writing -> ExpertStatus.Read
        record == card.record -> ExpertStatus.Unchanged
        else -> ExpertStatus.Written
    }

    private fun restore(backup: ExpertBackup) {
        mutableState.update { it.copy(backupStatus = ExpertStatus.Busy) }
        viewModelScope.launch(dispatchers.io) {
            val result = config.restore(backup)
            mutableState.update {
                it.copy(backupStatus = if (result is ExpertResult.Failed) ExpertStatus.Failed(result.reason) else ExpertStatus.Restored)
            }
            // the card of the function shows the record as it is now
            if (result is ExpertResult.Done) card(backup.function) { it.copy(record = result.record, edits = emptyMap()) }
            refreshBackups()
        }
    }

    private fun refreshBackups() {
        val list = backups.list()
        mutableState.update { it.copy(backups = list) }
    }

    private fun find(key: String): ExpertCard? = mutableState.value.cards.firstOrNull { it.function.key == key }

    private fun card(key: String, change: (ExpertCard) -> ExpertCard) {
        mutableState.update { state -> state.copy(cards = state.cards.map { if (it.function.key == key) change(it) else it }) }
    }
}
