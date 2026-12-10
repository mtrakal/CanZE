package lu.fisch.canze.domain.prediction

import androidx.compose.runtime.Immutable
import lu.fisch.canze.actors.Battery
import lu.fisch.canze.domain.car.Car

/** A field of the prediction screen. */
enum class PredictionField(val sid: String, internal val bit: Int) {
    /** `Sid.RangeEstimate`. */
    RANGE_ESTIMATE("654.42", bit = 0x08),

    /** `Sid.AvailableChargingPower` (AC, kW). */
    AVAILABLE_CHARGING_POWER("427.40", bit = 0x01),

    /** `Sid.UserSoC`. */
    USER_SOC("42e.0", bit = 0x02),

    /** `Sid.AverageBatteryTemperature`. */
    AVERAGE_BATTERY_TEMPERATURE("7bb.6104.600", bit = 0x04),

    /** `Sid.SOH`. */
    STATE_OF_HEALTH("7ec.623206.24", bit = 0x20),
}

/** One line of the prediction table: after [seconds] the battery is at [stateOfCharge] %. */
@Immutable
data class PredictionRow(
    val seconds: Int,
    val stateOfCharge: Int,
    /** Available range; null when the car's state of charge is 0 (the old screen kept the last text). */
    val range: Int?,
    /** DC charging power (kW). */
    val dcPower: Double,
)

/** A run of the prediction with the values it was based on. */
@Immutable
data class Prediction(
    val batteryTemperature: Int,
    val stateOfCharge: Int,
    /** AC charger power in whole kW; null: not charging (the table is cleared). */
    val chargerPower: Int?,
    /** Every 10th tick; empty when not charging. */
    val rows: List<PredictionRow>,
)

/**
 * `PredictionActivity`: collects one value of every field (and a charger power over 1 kW), then
 * runs the battery model of the car over 100 ticks. The tick length adapts after each run, so the
 * table covers the time until the battery is full.
 */
class ChargingPredictor(car: Car, private val battery: Battery = Battery()) {
    private var soc = 5.0
    private var soh = 100.0
    private var batteryTemperature = 10.0
    private var chargerPower = 22.0
    private var rangeEstimate = 1.0
    private var status = 0
    private var charging = false
    private var secondsPerTick = MAX_SECONDS_PER_TICK

    init {
        if (car == Car.ZOE_R240 || car == Car.ZOE_R90) {
            battery.dcPowerLowerLimit = 1.0
            battery.dcPowerUpperLimit = R_MOTOR_DC_LIMIT
        }
        battery.setBatteryType(
            when (car) {
                Car.ZOE_Q90, Car.ZOE_R90 -> BATTERY_41
                Car.SPRING -> BATTERY_SPRING
                else -> BATTERY_22
            },
        )
    }

    /** A field update; the prediction when all values are there. NaN values are ignored. */
    fun onValue(field: PredictionField, value: Double): Prediction? {
        if (value.isNaN()) return null
        record(field, value)
        status = status or field.bit
        val complete = status == ALL_BITS
        if (complete) status = 0
        return if (complete) run() else null
    }

    private fun record(field: PredictionField, value: Double) {
        when (field) {
            PredictionField.AVAILABLE_CHARGING_POWER -> {
                chargerPower = value
                charging = value > 1
                if (charging) status = status or CHARGING_BIT
            }

            PredictionField.USER_SOC -> soc = value

            PredictionField.AVERAGE_BATTERY_TEMPERATURE -> batteryTemperature = value

            PredictionField.RANGE_ESTIMATE -> rangeEstimate = value

            PredictionField.STATE_OF_HEALTH -> soh = value
        }
    }

    private fun run(): Prediction {
        val temperature = batteryTemperature.toInt()
        val socNow = soc.toInt()
        if (!charging) return Prediction(temperature, socNow, chargerPower = null, rows = emptyList())

        // set the battery object to an initial state equal to the real battery
        battery.timeRunning = 0
        battery.setStateOfHealth(soh)
        battery.setTemperature(batteryTemperature)
        battery.stateOfChargePerc = soc
        battery.setChargerPower(chargerPower)

        val rows = ArrayList<PredictionRow>()
        var tickFull = TICKS // tick when the battery is full
        for (tick in 1..TICKS) {
            battery.iterateCharging(secondsPerTick)
            val predicted = battery.stateOfChargePerc
            if (predicted >= FULL && tick < tickFull) tickFull = tick
            if (tick % ROW_TICKS == 0) {
                val range = if (soc > 0.0) (rangeEstimate * predicted / soc).toInt() else null
                rows += PredictionRow(battery.timeRunning, predicted.toInt(), range, battery.getDcPower())
            }
        }
        adaptTick(tickFull)
        return Prediction(temperature, socNow, ((chargerPower * TENTHS).toInt()) / TENTHS, rows)
    }

    /** The tick length of the next run (as `PredictionActivity.runPrediction`). */
    private fun adaptTick(tickFull: Int) {
        when {
            // not full within the table and below 8 hours: double the tick
            tickFull == TICKS && secondsPerTick < MAX_SECONDS_PER_TICK -> secondsPerTick *= 2

            // full after half the table: keep
            tickFull > TICKS / 2 -> Unit

            // full after a quarter of the table and over half an hour: half the tick
            tickFull > TICKS / QUARTER && secondsPerTick > MIN_SECONDS_PER_TICK -> secondsPerTick /= 2

            // full within a quarter of the table and over half an hour: quarter the tick
            secondsPerTick > MIN_SECONDS_PER_TICK -> secondsPerTick /= QUARTER
        }
    }

    private companion object {
        const val CHARGING_BIT = 0x10
        const val ALL_BITS = 0x3f
        const val TICKS = 100
        const val ROW_TICKS = 10
        const val FULL = 99
        const val QUARTER = 4
        const val TENTHS = 10

        /** 100 ticks of 288 s = 8 hours. */
        const val MAX_SECONDS_PER_TICK = 288

        /** Half an hour over 100 ticks. */
        const val MIN_SECONDS_PER_TICK = 18

        const val R_MOTOR_DC_LIMIT = 20.0
        const val BATTERY_22 = 22
        const val BATTERY_41 = 41
        const val BATTERY_SPRING = 26
    }
}
