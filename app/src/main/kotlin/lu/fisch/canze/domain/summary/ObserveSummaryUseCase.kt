package lu.fisch.canze.domain.summary

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.obd.FieldCatalog
import lu.fisch.canze.domain.obd.ObdRepository

/**
 * The rows of the summary screen, in order. A row may name several SIDs: the first one the car
 * knows is used (e.g. the odometer comes from the cluster on the Spring and from the EVC on the
 * ZOE). [withUnit]: the field's unit follows the value.
 */
enum class SummaryItem(val withUnit: Boolean, vararg val sids: String) {
    USER_SOC(false, "42e.0"),
    REAL_SOC(false, "7bb.6103.192"),
    HV_SOC(false, "7ec.622002.24"),
    AVAILABLE_ENERGY(false, "427.49"),
    RANGE(true, ObserveSummaryUseCase.RANGE_ESTIMATE),
    STATE_OF_HEALTH(false, "658.33", "7ec.623206.24"),
    HV_TEMPERATURE(false, "42e.44"),
    SPEED(true, "5d7.0"),
    DC_POWER(false, "800.6109.24"),
    TRIP_DISTANCE(true, ObserveSummaryUseCase.TRIP_METER_B),
    TRIP_ENERGY(false, ObserveSummaryUseCase.TRIP_ENERGY_B),

    /** Computed from the two rows above; shown only when the car has both. */
    TRIP_CONSUMPTION(true),
    ODOMETER(true, ObserveSummaryUseCase.REAL_ODOMETER, ObserveSummaryUseCase.EVC_ODOMETER),
    OUTSIDE_TEMPERATURE(false, "763.62200c.24", "764.6143.110"),
}

/** One shown row: the SID used (null for the trip consumption), its unit and value (NaN: none). */
data class SummaryLine(val item: SummaryItem, val sid: String?, val unit: String = "", val value: Double = Double.NaN)

/** `SummaryActivity`: the rows the car has, every field at 5 s. */
class ObserveSummaryUseCase(private val obd: ObdRepository, private val catalog: FieldCatalog) {

    /** The rows the current car shows, without values. */
    fun lines(): List<SummaryLine> {
        val lines = ArrayList<SummaryLine>()
        for (item in SummaryItem.entries) {
            line(item, lines)?.let { lines += it }
        }
        return lines
    }

    /** The row of [item] if the car shows it; the trip consumption needs both trip rows [before] it. */
    private fun line(item: SummaryItem, before: List<SummaryLine>): SummaryLine? {
        if (item == SummaryItem.TRIP_CONSUMPTION) {
            val sids = before.mapNotNull { it.sid }
            return if (TRIP_METER_B in sids && TRIP_ENERGY_B in sids) SummaryLine(item, null) else null
        }
        return item.sids.firstOrNull { catalog.exists(it) }?.let { SummaryLine(item, it, catalog.unit(it)) }
    }

    /** The rows with their values; the rows are chosen again after every reload of the definitions. */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<List<SummaryLine>> = catalog.changes.flatMapLatest { _ ->
        val lines = lines()
        obd.observe(lines.mapNotNull { it.sid }, INTERVAL).map { values ->
            lines.map { line -> line.sid?.let { line.copy(value = values[it] ?: Double.NaN) } ?: line }
        }
    }

    companion object {
        const val INTERVAL = 5_000

        /** `Sid.RangeEstimate`: 1023 = range not available. */
        const val RANGE_ESTIMATE = "654.42"
        const val TRIP_METER_B = "7ec.6233de.24"
        const val TRIP_ENERGY_B = "7ec.6233dd.24"

        /** `Sid.RealOdometer` (cluster) and `Sid.EVC_Odometer`: shown without decimals. */
        const val REAL_ODOMETER = "763.62f0d0.24"
        const val EVC_ODOMETER = "7ec.622006.24"
    }
}
