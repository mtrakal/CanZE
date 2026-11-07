package lu.fisch.canze.domain.speedcontrol

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import lu.fisch.canze.domain.obd.ObdRepository

/** An update of one of the fields of the average speed screen. */
sealed interface SpeedcontrolEvent {
    /** Trip meter B (km or mi). */
    data class TripMeter(val distance: Double) : SpeedcontrolEvent

    /** Real speed (km/h or mi/h). */
    data class Speed(val speed: Double) : SpeedcontrolEvent
}

/**
 * The fields of `SpeedcontrolActivity`, every 100 ms. The screen reacts to each trip meter update
 * (also when the value is the same), so the two fields come as separate events.
 */
class ObserveSpeedcontrolUseCase(private val obd: ObdRepository) {
    operator fun invoke(): Flow<SpeedcontrolEvent> = merge(
        obd.observe(listOf(TRIP_METER_B), INTERVAL).mapNotNull { values -> values[TRIP_METER_B]?.let { SpeedcontrolEvent.TripMeter(it) } },
        obd.observe(listOf(REAL_SPEED), INTERVAL).mapNotNull { values -> values[REAL_SPEED]?.let { SpeedcontrolEvent.Speed(it) } },
    )

    companion object {
        /** `Sid.TripMeterB`. */
        const val TRIP_METER_B = "7ec.6233de.24"

        /** `Sid.RealSpeed`. */
        const val REAL_SPEED = "5d7.0"

        /** Polling interval of both fields (ms). */
        const val INTERVAL = 100
    }
}

/**
 * The average speed measurement of `SpeedcontrolActivity`: after [start], the first trip meter
 * value is noted, the next different one starts the clock; from then on the average speed is the
 * driven distance over the time, between two changes of the trip meter interpolated with the
 * real speed.
 */
class AverageSpeedMeter {
    private var timeStart: Long = 0
    private var timeLast: Long = 0
    private var distanceStart = 0.0
    private var distanceLast = 0.0
    private var distanceInterpolated = 0.0
    private var speed = 0.0
    private var go = false

    /** What a trip meter update gave. */
    sealed interface Update {
        data object GotFirst : Update

        data object GotSecond : Update

        data object WaitSecond : Update

        /**
         * Measuring: [averageSpeed] is null when it is not shown (less than 100 m driven while
         * interpolating); the rest is for the details line.
         */
        data class Measuring(
            val averageSpeed: Double?,
            val distance: Double,
            val timeStart: Long,
            val timeEnd: Long,
            val speed: Double,
            val speedCalc: Double,
        ) : Update
    }

    /** Tap: start (or restart) the measurement. */
    fun start() {
        timeStart = 0
        distanceLast = 0.0
        go = true
    }

    fun onSpeed(speed: Double) {
        this.speed = speed
    }

    /** A trip meter update at [timeEnd] (ms); null before [start]. */
    fun onTripMeter(distanceEnd: Double, timeEnd: Long): Update? {
        if (!go) return null
        return if (timeStart != 0L) {
            var speedCalc = 0.0
            var averageSpeed: Double? = null
            // only update if distance changed ...
            if (distanceLast != distanceEnd) {
                distanceInterpolated = distanceEnd
                averageSpeed = ((distanceEnd - distanceStart) * MS_PER_HOUR) / (timeEnd - timeStart)
            } else {
                // interpolate distance using the speed
                distanceInterpolated += speed * (timeEnd - timeLast) / MS_PER_HOUR
                // at least 100m should have been driven in order to avoid "jumping" values
                if (distanceEnd - distanceStart > MIN_DISTANCE) {
                    speedCalc = ((distanceInterpolated - distanceStart) * MS_PER_HOUR) / (timeEnd - timeStart)
                    averageSpeed = speedCalc
                }
            }
            val update = Update.Measuring(averageSpeed, distanceEnd - distanceStart, timeStart, timeEnd, speed, speedCalc)
            distanceLast = distanceEnd
            timeLast = timeEnd
            update
        } else if (distanceLast == 0.0) {
            distanceLast = distanceEnd
            Update.GotFirst
        } else if (distanceLast != distanceEnd) {
            // set starting distance as long as starting time is not set
            distanceStart = distanceEnd
            distanceLast = distanceEnd
            distanceInterpolated = distanceEnd
            timeStart = timeEnd
            timeLast = timeEnd
            Update.GotSecond
        } else {
            Update.WaitSecond
        }
    }

    private companion object {
        const val MS_PER_HOUR = 3_600_000.0

        /** Interpolate only after 100 m (km). */
        const val MIN_DISTANCE = 0.1
    }
}
