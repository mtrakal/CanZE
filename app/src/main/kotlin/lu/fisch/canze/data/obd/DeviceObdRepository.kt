package lu.fisch.canze.data.obd

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.actors.VirtualField
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.FieldReading
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.interfaces.FieldListener

/**
 * [ObdRepository] over the `Fields` definitions and the poller of the current [Device]: a collected
 * flow registers its fields with the device (`addActivityField`, or `addApplicationField` for
 * [observeInBackground]) and listens to their updates; when the flow is cancelled it stops
 * listening and unregisters the fields nobody else observes through this repository.
 *
 * With [devices] a flow registers its fields again on every emission (a new device, reloaded field
 * definitions); without it (tests) the device is read when collection starts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DeviceObdRepository(
    private val device: () -> Device?,
    private val findField: (String) -> Field? = { Fields.instance.getBySID(it) },
    private val logger: Logger = AppLog,
    private val findFrame: (FrameId) -> Frame? = ::definedOrAdHocFrame,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val devices: Flow<Device?>? = null,
    /** Runs after background (application) fields were removed: other application fields may need registering again. */
    private val afterBackgroundFieldsRemoved: () -> Unit = {},
) : ObdRepository {

    /** How many collected flows of this repository poll each field on each device. */
    private data class Registration(val device: Device?, val field: Field, val background: Boolean)

    private val registrations = HashMap<Registration, Int>()

    override fun observe(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> =
        onEachDevice { observeFields(it, fieldSids, intervalMs, background = false) { field -> field.getValue() } }

    override fun observeInBackground(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> =
        onEachDevice { observeFields(it, fieldSids, intervalMs, background = true) { field -> field.getValue() } }

    override fun observeText(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, String>> =
        onEachDevice { observeFields(it, fieldSids, intervalMs, background = false) { field -> field.stringValue.orEmpty() } }

    override fun observeReadings(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, FieldReading>> =
        onEachDevice {
            observeFields(it, fieldSids, intervalMs, background = false) { field ->
                FieldReading(field.getValue(), field.decimals, if (field.isList()) field.listValue.orEmpty() else null)
            }
        }

    private fun <T> onEachDevice(block: (Device?) -> Flow<T>): Flow<T> =
        devices?.flatMapLatest(block) ?: flow { emitAll(block(device())) }

    private fun <T> observeFields(
        poller: Device?,
        fieldSids: List<String>,
        intervalMs: Int,
        background: Boolean,
        read: (Field) -> T,
    ): Flow<Map<String, T>> = callbackFlow {
        // requested SID -> field; like the screens, skip fields the car does not have
        val requested = LinkedHashMap<String, Field>()
        for (sid in fieldSids.distinct()) {
            val field = findField(sid)
            when {
                field == null -> logger.w("ObdRepository: SID $sid does not exist in class Fields")
                field.responseId == NOT_AVAILABLE -> logger.d("ObdRepository: SID $sid is not available on this car")
                else -> requested[sid] = field
            }
        }

        val values = LinkedHashMap<String, T>()
        for ((sid, field) in requested) values[sid] = read(field)
        // listeners get a copy of the field: find the requested SIDs by the field's SID
        val sidsOf = requested.entries.groupBy({ it.value.sID }, { it.key })
        val listener = FieldListener { update ->
            val snapshot = synchronized(values) {
                sidsOf[update.sID]?.forEach { values[it] = read(update) }
                LinkedHashMap(values)
            }
            trySend(snapshot)
        }

        trySend(synchronized(values) { LinkedHashMap(values) })
        val fields = requested.values.distinct()
        for (field in fields) register(Registration(poller, field, background), intervalMs, listener)

        awaitClose {
            var removedBackground = false
            for (field in fields) {
                if (unregister(Registration(poller, field, background), listener) && background) removedBackground = true
            }
            if (removedBackground) afterBackgroundFieldsRemoved()
        }
    }.conflate()

    override suspend fun request(frame: FrameId, pausePoller: Boolean, updateFields: Boolean): ObdResponse =
        withContext(io) {
            val poller = device() ?: return@withContext ObdResponse.Error("no device")
            val target = findFrame(frame)
                ?: return@withContext ObdResponse.Error("unknown frame " + Integer.toHexString(frame.canId) + "." + frame.responseId)
            send(poller, target, pausePoller, updateFields)
        }

    override suspend fun request(ecu: EcuAddress, responseId: String): ObdResponse =
        withContext(io) {
            val poller = device() ?: return@withContext ObdResponse.Error("no device")
            // the ECU of the car definitions on that address, else one only for this request
            val sending = Ecus.instance.getByFromId(ecu.fromId)?.takeIf { it.toId == ecu.toId }
                ?: Ecu(ecu.name, 0, "", ecu.fromId, ecu.toId, ecu.name, "", "", ecu.startDiag, false)
            send(poller, Frame(ecu.fromId, 0, sending, responseId, null), pausePoller = true, updateFields = false)
        }

    private fun send(poller: Device, target: Frame, pausePoller: Boolean, updateFields: Boolean): ObdResponse {
        val message = if (pausePoller) poller.injectRequest(target) else poller.requestFrame(target)
        return when {
            message == null -> ObdResponse.Error("no answer")

            message.isError -> ObdResponse.Error(message.getError().orEmpty())

            else -> {
                if (updateFields) message.onMessageCompleteEvent()
                ObdResponse.Data(message.getData())
            }
        }
    }

    // Field keeps its listeners in a plain list: flows collected on different threads must not
    // add or remove at the same time, hence one lock for the listeners and the counts
    private fun register(key: Registration, intervalMs: Int, listener: FieldListener) {
        synchronized(registrations) {
            key.field.addListener(listener)
            registrations[key] = (registrations[key] ?: 0) + 1
        }
        val poller = key.device ?: return
        if (key.background) poller.addApplicationField(key.field, intervalMs) else poller.addActivityField(key.field, intervalMs)
    }

    /** Stops listening; true when this was the last flow polling the field on that device (it is removed). */
    private fun unregister(key: Registration, listener: FieldListener): Boolean {
        val last = synchronized(registrations) {
            key.field.removeListener(listener)
            val count = (registrations[key] ?: 1) - 1
            if (count <= 0) registrations.remove(key) else registrations[key] = count
            count <= 0
        }
        val poller = key.device
        if (last && poller != null) {
            if (!key.background) {
                poller.removeActivityField(key.field)
            } else {
                // a virtual field was registered through the real fields it is computed from
                val field = key.field
                if (field is VirtualField) field.fields.forEach { poller.removeApplicationField(it) } else poller.removeApplicationField(field)
            }
        }
        return last
    }

    private companion object {
        /** responseId of fields a car type does not have (see `CanzeActivity.addField`). */
        const val NOT_AVAILABLE = "999999"

        /** The frame from the car's definitions, else (with a response id) one for the sending ECU. */
        fun definedOrAdHocFrame(id: FrameId): Frame? {
            val responseId = id.responseId ?: return Frames.instance.getById(id.canId)
            return Frames.instance.getById(id.canId, responseId)
                ?: Ecus.instance.getByFromId(id.canId)?.let { Frame(id.canId, 0, it, responseId, null) }
        }
    }
}
