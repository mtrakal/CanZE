package lu.fisch.canze.domain.charging

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.ObdRepository

/** What the charging screen shows. A value is NaN while the car has not sent it, null when the car does not have the field. */
data class ChargingStatus(
    /** Max battery charge / regen power, kW. */
    val maxCharge: Double? = null,
    /** Power the charger offers, kW. */
    val availableChargingPower: Double? = null,
    /** DC power into the battery, kW. */
    val dcPower: Double? = null,
    /** km; 1023 or more is "no estimate". */
    val rangeEstimate: Double? = null,
    /** %. */
    val userSoc: Double? = null,
    val realSoc: Double? = null,
    val stateOfHealth: Double? = null,
    /** Mean battery temperature, °C. */
    val hvTemperature: Double? = null,
)

/**
 * The values of the charging screen (was `ChargingActivity`), every 5 s. On a ZOE phase 2 the EVC
 * session is kept open every 2 s (the activity polled "7ec.5003.0" for that, without showing it).
 */
class ObserveChargingUseCase(private val obd: ObdRepository, private val car: () -> Car) {
    operator fun invoke(): Flow<ChargingStatus> {
        val session: Flow<Unit> = if (car() == Car.ZOE_PH2) obd.observe(listOf(EVC_SESSION), INTERVAL_SESSION).map { } else flowOf(Unit)
        return combine(obd.observe(SIDS, INTERVAL), session) { v, _ ->
            ChargingStatus(
                maxCharge = v[Sid.MaxCharge],
                availableChargingPower = v[Sid.AvailableChargingPower],
                dcPower = v[Sid.DcPowerIn],
                rangeEstimate = v[Sid.RangeEstimate],
                userSoc = v[Sid.UserSoC],
                realSoc = v[Sid.RealSoC],
                stateOfHealth = v[Sid.SOH],
                hvTemperature = v[Sid.HvTemp],
            )
        }
    }

    companion object {
        /** Opens the EVC extended session on a ZOE phase 2. */
        const val EVC_SESSION = "7ec.5003.0"
        const val INTERVAL_SESSION = 2_000
        const val INTERVAL = 5_000

        /** In the order the activity added them. */
        val SIDS = listOf(
            Sid.MaxCharge,
            Sid.UserSoC,
            Sid.RealSoC,
            Sid.SOH,
            Sid.RangeEstimate,
            Sid.DcPowerIn,
            Sid.AvailableChargingPower,
            Sid.HvTemp,
        )
    }
}
