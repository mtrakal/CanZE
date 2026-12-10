package lu.fisch.canze.domain.charging

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * One of the last charging sessions the car remembers. A value is NaN while the car has not sent
 * it, null when the car does not have the field. End status and type are the raw numbers of
 * `list_ChargingHistEnd` / `list_ChargingHistTyp`.
 */
@Immutable
data class ChargingSession(
    /** Odometer at the session, km. */
    val odometer: Double? = null,
    val endStatus: Double? = null,
    val type: Double? = null,
    /** State of charge at the end, %. */
    val endSoc: Double? = null,
    /** Battery temperature at the end, °C. */
    val endTemperature: Double? = null,
    /** Minutes. */
    val duration: Double? = null,
)

/** The charging history screen: the last [SESSIONS] sessions (newest first) and the totals. */
@Immutable
data class ChargingHistory(
    val sessions: List<ChargingSession> = List(SESSIONS) { ChargingSession() },
    /** Energy taken from the battery over its life, kWh. */
    val totalKwh: Double? = null,
    /** Energy regained by braking, kWh; null on a ZOE phase 1 (no such field). */
    val regenKwh: Double? = null,
    val fullCharges: Double? = null,
    val partialCharges: Double? = null,
) {
    companion object {
        const val SESSIONS = 10
    }
}

/**
 * The charging history of the current car (was `ChargingHistActivity`): ten sessions of six fields
 * and the totals, all as often as their frames come (the activity added them without interval).
 */
class ObserveChargingHistoryUseCase(private val obd: ObdRepository, private val car: () -> Car) {
    operator fun invoke(): Flow<ChargingHistory> {
        val sids = sids(car())
        val regen = regenSid(car())
        return obd.observe(sids, ObdRepository.INTERVAL_FRAME_RATE).map { v ->
            ChargingHistory(
                sessions = (0 until ChargingHistory.SESSIONS).map { i ->
                    ChargingSession(
                        odometer = v[odometerSid(i)],
                        endStatus = v[endStatusSid(i)],
                        type = v[typeSid(i)],
                        endSoc = v[endSocSid(i)],
                        endTemperature = v[endTemperatureSid(i)],
                        duration = v[durationSid(i)],
                    )
                },
                totalKwh = v[Sid.Total_kWh],
                regenKwh = regen?.let { v[it] },
                fullCharges = v[Sid.Counter_Full],
                partialCharges = v[Sid.Counter_Partial],
            )
        }
    }

    companion object {
        /** Start bit of the newest session and the field width: 24 bit odometers, 8 bit states, 16 bit SOC and duration. */
        private const val ODOMETER_START = 240
        private const val ODOMETER_BITS = 24
        private const val BYTE_START = 96
        private const val BYTE_BITS = 8
        private const val WORD_START = 168
        private const val WORD_BITS = 16

        /** Session [i] (0 = newest) sits at a lower start bit the older it is. */
        fun odometerSid(i: Int) = Sid.Preamble_KM + (ODOMETER_START - i * ODOMETER_BITS)
        fun endStatusSid(i: Int) = Sid.Preamble_END + (BYTE_START - i * BYTE_BITS)
        fun typeSid(i: Int) = Sid.Preamble_TYP + (BYTE_START - i * BYTE_BITS)
        fun endSocSid(i: Int) = Sid.Preamble_SOC + (WORD_START - i * WORD_BITS)
        fun endTemperatureSid(i: Int) = Sid.Preamble_TMP + (BYTE_START - i * BYTE_BITS)
        fun durationSid(i: Int) = Sid.Preamble_DUR + (WORD_START - i * WORD_BITS)

        /** The regenerated energy: a ZOE phase 2 and a Spring have it in different fields, a phase 1 not at all. */
        fun regenSid(car: Car): String? = when (car) {
            Car.ZOE_PH2 -> Sid.Total_Regen_kWh
            Car.SPRING -> Sid.Total_Spring_Regen_kWh
            else -> null
        }

        /** In the order the activity added them. */
        fun sids(car: Car): List<String> = buildList {
            for (i in 0 until ChargingHistory.SESSIONS) {
                add(odometerSid(i))
                add(endStatusSid(i))
                add(typeSid(i))
                add(endSocSid(i))
                add(endTemperatureSid(i))
                add(durationSid(i))
            }
            add(Sid.Total_kWh)
            add(Sid.Counter_Full)
            add(Sid.Counter_Partial)
            regenSid(car)?.let { add(it) }
        }
    }
}
