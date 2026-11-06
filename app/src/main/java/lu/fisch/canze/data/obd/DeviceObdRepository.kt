package lu.fisch.canze.data.obd

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.obd.ObdRepository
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
) : ObdRepository {

    /** How many collected flows of this repository poll each field. */
    private val registrations = HashMap<Field, Int>()

    override fun observe(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> = callbackFlow {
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

        val values = LinkedHashMap<String, Double>()
        for ((sid, field) in requested) values[sid] = field.getValue()
        // listeners get a copy of the field: find the requested SIDs by the field's SID
        val sidsOf = requested.entries.groupBy({ it.value.sID }, { it.key })
        val listener = FieldListener { update ->
            val snapshot = synchronized(values) {
                sidsOf[update.sID]?.forEach { values[it] = update.getValue() }
                LinkedHashMap(values)
            }
            trySend(snapshot)
        }

        trySend(synchronized(values) { LinkedHashMap(values) })
        val poller = device()
        val fields = requested.values.distinct()
        for (field in fields) {
            field.addListener(listener)
            register(poller, field, intervalMs)
        }

        awaitClose {
            for (field in fields) {
                field.removeListener(listener)
                unregister(poller, field)
            }
        }
    }.conflate()

    private fun register(poller: Device?, field: Field, intervalMs: Int) {
        synchronized(registrations) { registrations[field] = (registrations[field] ?: 0) + 1 }
        poller?.addActivityField(field, intervalMs)
    }

    private fun unregister(poller: Device?, field: Field) {
        val last = synchronized(registrations) {
            val count = (registrations[field] ?: 1) - 1
            if (count <= 0) registrations.remove(field) else registrations[field] = count
            count <= 0
        }
        if (last) poller?.removeActivityField(field)
    }

    private companion object {
        /** responseId of fields a car type does not have (see `CanzeActivity.addField`). */
        const val NOT_AVAILABLE = "999999"
    }
}
