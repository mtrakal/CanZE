package lu.fisch.canze.domain.battery

/** What the battery screen shows. A value is NaN while the car has not sent it yet. */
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
)
