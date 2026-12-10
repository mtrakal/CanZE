package lu.fisch.canze.domain.battery

import androidx.compose.runtime.Immutable

/** What the battery screen shows. A value is NaN while the car has not sent it yet. */
@Immutable
data class BatteryStatus(
    /** State of health, %. */
    val stateOfHealth: Double,
    /** State of charge of the cells, %. */
    val realStateOfCharge: Double,
    /** State of charge shown on the dashboard, %. */
    val userStateOfCharge: Double,
    /** Voltage of every cell, V (96 cells on a ZOE, 72 on a Spring). */
    val cellVoltages: List<Double>,
    /** Temperature of every module, °C. */
    val moduleTemperatures: List<Double>,
    /** Serial number of the battery; null while it is not known. */
    val serial: BatterySerial? = null,
)

/** The battery serial number: a number on a ZOE, the VIN text on a Spring (its LBC has none). */
@Immutable
sealed interface BatterySerial {
    data class Number(val value: Long) : BatterySerial

    data class Text(val value: String) : BatterySerial
}
