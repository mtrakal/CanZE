package lu.fisch.canze.data.obd

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.interfaces.FieldListener

/**
 * [ObdRepository] over the `Fields` definitions and the poller of the current [Device]: a collected
 * flow registers its fields with the device (`addActivityField`) and listens to their updates; when
 * the flow is cancelled it stops listening and unregisters the fields nobody else observes through
 * this repository.
 *
 * The device is read when collection starts; a device created later (settings changed) gets the
 * fields once the flow is collected again, as with the screens' `initListeners`.
 */
class DeviceObdRepository(
    private val device: () -> Device?,
    private val findField: (String) -> Field? = { Fields.instance.getBySID(it) },
    private val logger: Logger = AppLog,
    private val findFrame: (FrameId) -> Frame? = ::definedOrAdHocFrame,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ObdRepository {

    /** How many collected flows of this repository poll each field. */
    private val registrations = HashMap<Field, Int>()

    override fun observe(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> =
        observeFields(fieldSids, intervalMs) { it.getValue() }

    override fun observeText(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, String>> =
        observeFields(fieldSids, intervalMs) { it.stringValue ?: "" }

    private fun <T> observeFields(fieldSids: List<String>, intervalMs: Int, read: (Field) -> T): Flow<Map<String, T>> = callbackFlow {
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
        val poller = device()
        val fields = requested.values.distinct()
        for (field in fields) register(poller, field, intervalMs, listener)

        awaitClose {
            for (field in fields) unregister(poller, field, listener)
        }
    }.conflate()

    override suspend fun request(frame: FrameId, pausePoller: Boolean, updateFields: Boolean): ObdResponse =
        withContext(io) {
            val poller = device() ?: return@withContext ObdResponse.Error("no device")
            val target = findFrame(frame)
                ?: return@withContext ObdResponse.Error("unknown frame " + Integer.toHexString(frame.canId) + "." + frame.responseId)
            val message = if (pausePoller) poller.injectRequest(target) else poller.requestFrame(target)
            when {
                message == null -> ObdResponse.Error("no answer")
                message.isError -> ObdResponse.Error(message.getError() ?: "")
                else -> {
                    if (updateFields) message.onMessageCompleteEvent()
                    ObdResponse.Data(message.getData())
                }
            }
        }

    // Field keeps its listeners in a plain list: flows collected on different threads must not
    // add or remove at the same time, hence one lock for the listeners and the counts
    private fun register(poller: Device?, field: Field, intervalMs: Int, listener: FieldListener) {
        synchronized(registrations) {
            field.addListener(listener)
            registrations[field] = (registrations[field] ?: 0) + 1
        }
        poller?.addActivityField(field, intervalMs)
    }

    private fun unregister(poller: Device?, field: Field, listener: FieldListener) {
        val last = synchronized(registrations) {
            field.removeListener(listener)
            val count = (registrations[field] ?: 1) - 1
            if (count <= 0) registrations.remove(field) else registrations[field] = count
            count <= 0
        }
        if (last) poller?.removeActivityField(field)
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
