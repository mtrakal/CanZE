package lu.fisch.canze.ui.ddt

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.ddt.CarMatch
import lu.fisch.canze.domain.ddt.DdtArchiveEntry
import lu.fisch.canze.domain.ddt.DdtBackup
import lu.fisch.canze.domain.ddt.DdtBrowserUseCase
import lu.fisch.canze.domain.ddt.DdtCarScanUseCase
import lu.fisch.canze.domain.ddt.DdtDefinitions
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtFile
import lu.fisch.canze.domain.ddt.DdtReading
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.ddt.DdtWriteResult
import lu.fisch.canze.domain.ddt.DdtWriteUseCase
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.ddt.carMatches
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.ui.mvi.MviViewModel

/**
 * The values of a write being edited: [inputs] by data name as typed, [before] as read when the
 * editor opened; [confirming] once the user asked to write, [invalid] the data whose input is no value.
 */
@Immutable
data class DdtEdit(
    val request: String,
    val inputs: Map<String, String>,
    val before: Map<String, String> = inputs,
    val confirming: Boolean = false,
    val invalid: List<String> = emptyList(),
)

/** A write that was done: the values before it ([backup]) and as read back ([after]), waiting for "OK" or "restore". */
@Immutable
data class DdtReview(val backup: DdtBackup, val after: Map<String, DdtValue>)

/** What became of the last write of [request]. */
@Immutable
sealed interface DdtWriteStatus {
    val request: String

    data class Failed(override val request: String, val reason: String) : DdtWriteStatus

    data class Kept(override val request: String) : DdtWriteStatus

    data class Restored(override val request: String) : DdtWriteStatus

    data class RestoreFailed(override val request: String, val reason: String) : DdtWriteStatus
}

@Immutable
data class DdtState(
    /** The ECU definition the user opened, null before. */
    val ecu: DdtEcu? = null,
    /** The requests of [ecu] that can write (a write of data with a read request for its backup). */
    val writable: Set<String> = emptySet(),
    val loading: Boolean = false,
    val loadFailure: String? = null,
    /** Shows the requests whose name contains this text (any case). */
    val filter: String = "",
    /** The request being sent, by name; one at a time, they share the dongle. */
    val running: String? = null,
    /** The last answer of each request sent, by request name. */
    val readings: Map<String, DdtReading> = emptyMap(),
    val edit: DdtEdit? = null,
    val review: DdtReview? = null,
    val writeStatus: DdtWriteStatus? = null,
    /** The backups of every DDT write, newest first; [restorable] the ids that the open definition can write back. */
    val backups: List<ExpertBackup> = emptyList(),
    val restorable: Set<String> = emptySet(),
    /** The backup the user wants to write back, waiting for the confirmation. */
    val restoring: ExpertBackup? = null,
    val restoreStatus: DdtWriteStatus? = null,
    /** The archive the user opened (its location), with its ECU [entries]; [ecu] is the one picked from it. */
    val archive: String? = null,
    val entries: List<DdtArchiveEntry> = emptyList(),
    /** Shows the entries with all words of this text (name, file, group, car). */
    val entryFilter: String = "",
    /** Shows only the entries of a ZOE, if the archive has an index that says which. */
    val onlyZoe: Boolean = true,
    /** The ECUs that answered the car scan, by DDT address; null before a scan. */
    val car: Map<String, EcuIdent>? = null,
    val scanning: Boolean = false,
    /** Shows only the entries that fit the scanned car ([carMatches]). */
    val onlyCar: Boolean = false,
    /** The archive entry the open [ecu] came from; null for a single file. */
    val entry: String? = null,
) {
    /** True if the archive's index names the cars of its ECUs. */
    val entriesHaveCars: Boolean
        get() = entries.any { it.projects.isNotEmpty() }

    /** How the entries fit the scanned car, by file; empty before a scan. */
    val carMatches: Map<String, CarMatch> by lazy { car?.let { carMatches(entries, it) }.orEmpty() }

    /** How the open archive entry fits the scanned car; null without a scan or when it does not fit. */
    val entryMatch: CarMatch?
        get() = entry?.let { carMatches[it] }

    val shownEntries: List<DdtArchiveEntry>
        get() = entries.filter { entry ->
            val byCar = if (onlyCar && car != null) entry.file in carMatches else !onlyZoe || !entriesHaveCars || entry.zoe
            byCar && entry.matches(entryFilter)
        }

    val requests: List<DdtRequest>
        get() = ecu?.requests.orEmpty().filter { it.name.lowercase(Locale.ROOT).contains(filter.trim().lowercase(Locale.ROOT)) }
}

sealed interface DdtIntent {
    /** Opens the definition at [location] (a content URI from the file picker). */
    data class Open(val location: String) : DdtIntent

    /** Opens the ECU [file] of the open archive. */
    data class OpenEntry(val file: String) : DdtIntent

    /** Back to the ECUs of the open archive. */
    data object ChooseEntry : DdtIntent

    data class FilterEntries(val text: String) : DdtIntent

    data class OnlyZoe(val on: Boolean) : DdtIntent

    /** Reads which ECUs the car has, to show only their entries. */
    data object ScanCar : DdtIntent

    data class OnlyCar(val on: Boolean) : DdtIntent

    data class Filter(val text: String) : DdtIntent

    /** Sends the read request [name] of the open ECU. */
    data class Read(val name: String) : DdtIntent

    /** Reads the current values of the write [name] and opens them for editing. */
    data class Edit(val name: String) : DdtIntent

    data class Input(val data: String, val text: String) : DdtIntent

    /** The user wants to write the edited values: asks for the confirmation. */
    data object AskWrite : DdtIntent

    /** "Yes, write": backs the values up and writes. */
    data object ConfirmWrite : DdtIntent

    /** "No" or closing the editor: nothing is written. */
    data object CancelWrite : DdtIntent

    /** After a write: everything is OK. */
    data object Keep : DdtIntent

    /** After a write: write the backup back. */
    data object Revert : DdtIntent

    /** Asks to write the backup [id] from the list back. */
    data class Restore(val id: String) : DdtIntent

    data object ConfirmRestore : DdtIntent

    data object CancelRestore : DdtIntent
}

sealed interface DdtEffect

/** The ECU definitions the user imports (DDT4All JSON): read requests on demand, writes with confirmation, backup and review. */
class DdtViewModel(
    private val definitions: DdtDefinitions,
    private val browser: DdtBrowserUseCase,
    private val writer: DdtWriteUseCase,
    private val dispatchers: DispatcherProvider,
    private val scanner: DdtCarScanUseCase? = null,
) : MviViewModel<DdtState, DdtIntent, DdtEffect>() {

    private val mutableState = MutableStateFlow(DdtState())
    override val state: StateFlow<DdtState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatchers.io) { refreshBackups() }
    }

    override fun onIntent(intent: DdtIntent) {
        when (intent) {
            is DdtIntent.Open -> load(intent.location) { definitions.open(intent.location) }
            is DdtIntent.OpenEntry -> mutableState.value.archive?.let { load(it, intent.file) { definitions.openEntry(it, intent.file).map(DdtFile::Ecu) } }
            DdtIntent.ChooseEntry -> mutableState.update { it.archived() }
            is DdtIntent.FilterEntries -> mutableState.update { it.copy(entryFilter = intent.text) }
            is DdtIntent.OnlyZoe -> mutableState.update { it.copy(onlyZoe = intent.on) }
            DdtIntent.ScanCar -> scanCar()
            is DdtIntent.OnlyCar -> mutableState.update { it.copy(onlyCar = intent.on) }
            is DdtIntent.Filter -> mutableState.update { it.copy(filter = intent.text) }
            is DdtIntent.Read -> mutableState.value.ecu?.request(intent.name)?.let { request -> send(request.name) { ecu -> read(ecu, request) } }
            is DdtIntent.Edit -> edit(intent.name)
            is DdtIntent.Input -> mutableState.update { it.copy(edit = it.edit?.let { e -> e.copy(inputs = e.inputs + (intent.data to intent.text)) }) }
            DdtIntent.AskWrite -> askWrite()
            DdtIntent.ConfirmWrite -> confirmWrite()
            DdtIntent.CancelWrite -> mutableState.update { it.copy(edit = null) }
            DdtIntent.Keep -> mutableState.update { it.copy(review = null, writeStatus = it.review?.let { r -> DdtWriteStatus.Kept(r.backup.request) }) }
            DdtIntent.Revert -> revert()
            is DdtIntent.Restore -> mutableState.update { s -> s.copy(restoring = s.backups.firstOrNull { it.id == intent.id && it.id in s.restorable }) }
            DdtIntent.ConfirmRestore -> confirmRestore()
            DdtIntent.CancelRestore -> mutableState.update { it.copy(restoring = null) }
        }
    }

    /** Shows what [open] finds at [location]: an ECU (of the open archive if [location] is its), or an archive. */
    private fun load(location: String, entry: String? = null, open: suspend () -> Result<DdtFile>) {
        if (mutableState.value.loading) return
        mutableState.update { it.copy(loading = true, loadFailure = null) }
        viewModelScope.launch(dispatchers.io) {
            open().fold(
                onSuccess = { file ->
                    val writable = (file as? DdtFile.Ecu)?.ecu?.let { ecu -> ecu.requests.filter { writer.backupRequest(ecu, it) != null }.map { it.name } }
                    mutableState.update { it.opened(location, file, writable.orEmpty().toSet()).copy(entry = entry) }
                    refreshBackups()
                },
                onFailure = { e -> mutableState.update { it.copy(loading = false, loadFailure = e.message ?: e.javaClass.simpleName) } },
            )
        }
    }

    /** Runs [block] for the request [name] on the dongle, one request at a time. */
    private fun send(name: String, block: suspend (DdtEcu) -> Unit) {
        val current = mutableState.value
        val ecu = current.ecu
        if (ecu == null || current.running != null) return
        mutableState.update { it.copy(running = name) }
        viewModelScope.launch(dispatchers.io) {
            try {
                block(ecu)
            } finally {
                refreshBackups()
                mutableState.update { it.copy(running = null) }
            }
        }
    }

    private fun scanCar() {
        val current = mutableState.value
        if (scanner == null || current.scanning || current.running != null) return
        mutableState.update { it.copy(scanning = true) }
        viewModelScope.launch(dispatchers.io) {
            try {
                val car = scanner.scan()
                mutableState.update { it.copy(car = car, onlyCar = car.isNotEmpty()) }
            } finally {
                mutableState.update { it.copy(scanning = false) }
            }
        }
    }

    private suspend fun read(ecu: DdtEcu, request: DdtRequest): DdtReading {
        val reading = browser.read(ecu, request)
        mutableState.update { it.copy(readings = it.readings + (request.name to reading)) }
        return reading
    }

    private fun edit(name: String) {
        val ecu = mutableState.value.ecu
        val request = ecu?.request(name)
        val reader = if (ecu != null && request != null) writer.backupRequest(ecu, request) else null
        if (ecu == null || request == null || reader == null) return
        send(name) { _ ->
            val names = request.sentItems.map { item -> item.data }
            when (val reading = read(ecu, reader)) {
                is DdtReading.Failed -> mutableState.update { it.copy(writeStatus = DdtWriteStatus.Failed(name, "backup: ${reading.reason}")) }

                is DdtReading.Values -> {
                    val inputs = reading.values.filterKeys { it in names }.mapValues { (_, value) -> inputText(value) }
                    mutableState.update { it.copy(edit = DdtEdit(name, inputs), writeStatus = null) }
                }
            }
        }
    }

    private fun askWrite() {
        val current = mutableState.value
        val edit = current.edit ?: return
        val ecu = current.ecu ?: return
        val invalid = edit.inputs.filter { (data, text) -> ecu.data[data]?.let { inputValue(it, text) } == null }.keys.toList()
        mutableState.update { it.copy(edit = edit.copy(confirming = invalid.isEmpty(), invalid = invalid)) }
    }

    private fun confirmWrite() {
        val current = mutableState.value
        val edit = current.edit?.takeIf { it.confirming }
        val ecu = current.ecu
        val request = edit?.let { ecu?.request(it.request) }
        if (edit == null || ecu == null || request == null) return
        val values = edit.inputs.mapNotNull { (data, text) -> ecu.data[data]?.let { inputValue(it, text) }?.let { data to it } }.toMap()
        mutableState.update { it.copy(edit = null) }
        send(request.name) { _ ->
            when (val result = writer.write(ecu, request, values)) {
                is DdtWriteResult.Failed -> mutableState.update { it.copy(writeStatus = DdtWriteStatus.Failed(request.name, result.reason)) }
                is DdtWriteResult.Done -> mutableState.update { it.copy(review = DdtReview(result.backup, result.after)) }
            }
        }
    }

    private fun revert() {
        val review = mutableState.value.review ?: return
        mutableState.update { it.copy(review = null) }
        send(review.backup.request) { ecu ->
            val status = restoreStatus(review.backup.request, writer.restore(ecu, review.backup.record))
            mutableState.update { it.copy(writeStatus = status) }
        }
    }

    private fun confirmRestore() {
        val backup = mutableState.value.restoring ?: return
        mutableState.update { it.copy(restoring = null) }
        send(backup.function) { ecu ->
            val status = restoreStatus(backup.function, writer.restore(ecu, backup))
            mutableState.update { it.copy(restoreStatus = status) }
        }
    }

    private fun refreshBackups() {
        val list = writer.backups()
        mutableState.update { s ->
            val ecu = s.ecu
            s.copy(backups = list, restorable = if (ecu == null) emptySet() else list.filter { writer.restorable(ecu, it) != null }.map { it.id }.toSet())
        }
    }
}

private fun restoreStatus(request: String, failure: String?): DdtWriteStatus =
    failure?.let { DdtWriteStatus.RestoreFailed(request, it) } ?: DdtWriteStatus.Restored(request)

/** A fresh state without an ECU that keeps the open archive, its filters and the backups. */
private fun DdtState.archived() =
    DdtState(archive = archive, entries = entries, entryFilter = entryFilter, onlyZoe = onlyZoe, car = car, onlyCar = onlyCar, backups = backups)

/** The state after [file] was opened at [location]: an ECU of the open archive keeps the archive. */
private fun DdtState.opened(location: String, file: DdtFile, writable: Set<String>): DdtState = when (file) {
    is DdtFile.Archive -> DdtState(archive = location, entries = file.entries, car = car, onlyCar = onlyCar, backups = backups)
    is DdtFile.Ecu -> (if (location == archive) archived() else DdtState(backups = backups)).copy(ecu = file.ecu, writable = writable)
}
