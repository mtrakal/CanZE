package lu.fisch.canze.domain.demo

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * The drive of the demo mode ([DemoScenario]), [t] in seconds since the demo started: 10 minute laps
 * of a stop at the lights, then town and country road, with its power, state of charge, battery
 * voltage and wheel torque.
 */
object DemoDrive {
    /** km/h: stopped for the first 30 s of a lap, then a wavy drive between about 20 and 110 km/h. */
    fun speed(t: Double): Double {
        val lap = t % LAP_S
        if (lap < STOP_S) return 0.0
        val drive = lap - STOP_S
        // pull away over 15 s, slow down over the last 15 s of the lap
        val ramp = minOf(1.0, drive / RAMP_S, (LAP_S - lap) / RAMP_S)
        val wave = CRUISE_KMH + CRUISE_SWING * sin(2 * PI * drive / CRUISE_PERIOD_S) + RIPPLE * sin(2 * PI * drive / RIPPLE_PERIOD_S)
        return (wave * ramp).coerceIn(0.0, MAX_KMH)
    }

    /** km/h per second. */
    fun acceleration(t: Double): Double = speed(t + 1) - speed(t)

    /** Battery power, kW, positive: drawing, negative: regeneration. */
    fun power(t: Double): Double {
        val v = speed(t)
        if (v < 1) return AUX_KW
        val p = AUX_KW + ROLLING * v + AERO * v * v + INERTIA * acceleration(t) * v
        return p.coerceIn(-MAX_REGEN_KW, MAX_POWER_KW)
    }

    /** Usable state of charge, %: from 80 down to 40 over five hours, then again. */
    fun userSoc(t: Double): Double = SOC_TOP - (t % SOC_PERIOD_S) / SOC_PERIOD_S * SOC_DROP

    /** Battery voltage, V: higher with a fuller battery, sagging under load. */
    fun voltage(t: Double): Double = VOLT_BASE + VOLT_PER_SOC * userSoc(t) - VOLT_SAG * power(t)

    /** Wheel torque, Nm: accelerating positive, braking negative. */
    fun wheelTorque(t: Double): Double {
        val v = max(speed(t), MIN_TORQUE_KMH)
        return (power(t) * W_PER_KW * WHEEL_RADIUS_M / (v / KMH_PER_MS)).coerceIn(-MAX_BRAKE_NM, MAX_TORQUE_NM)
    }

    const val MS_PER_S = 1000.0
    const val S_PER_H = 3600.0
    private const val LAP_S = 600.0
    private const val STOP_S = 30.0
    private const val RAMP_S = 15.0
    const val CRUISE_KMH = 65.0
    private const val CRUISE_SWING = 40.0
    private const val CRUISE_PERIOD_S = 200.0
    private const val RIPPLE = 8.0
    private const val RIPPLE_PERIOD_S = 23.0
    private const val MAX_KMH = 130.0
    private const val AUX_KW = 1.2
    private const val ROLLING = 0.04
    private const val AERO = 0.0012
    private const val INERTIA = 0.06
    private const val MAX_REGEN_KW = 35.0
    private const val MAX_POWER_KW = 75.0
    private const val SOC_TOP = 80.0
    private const val SOC_DROP = 40.0
    private const val SOC_PERIOD_S = 5 * S_PER_H
    private const val VOLT_BASE = 340.0
    private const val VOLT_PER_SOC = 0.8
    private const val VOLT_SAG = 0.3
    const val W_PER_KW = 1000.0
    private const val WHEEL_RADIUS_M = 0.31
    private const val KMH_PER_MS = 3.6
    private const val MIN_TORQUE_KMH = 10.0
    private const val MAX_TORQUE_NM = 2000.0
    private const val MAX_BRAKE_NM = 1500.0
}
