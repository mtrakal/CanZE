package lu.fisch.canze.domain.home

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.obd.FieldCatalog
import lu.fisch.canze.domain.obd.ObdRepository

/** The values of the status card of the modern home screen; NaN (null for the plug) while the car sent none. */
data class HomeStatus(
    /** Usable state of charge, %. */
    val userSoc: Double = Double.NaN,
    /** Range estimate, km (mi in miles mode, as the field gives it). */
    val range: Double = Double.NaN,
    /** State of health, %. */
    val stateOfHealth: Double = Double.NaN,
    /** 12 V battery voltage, V. */
    val auxVoltage: Double = Double.NaN,
    /** The charging cable is in; null: not known. */
    val plugged: Boolean? = null,
)

/**
 * The status card of the modern home screen: usable SOC, range, SOH, 12 V and the plug, each from
 * the first field of its list the car has (as the summary screen picks them), every [INTERVAL] ms
 * while the home screen is shown. The tiles show no live values (decided for plan 2).
 *
 * The fields are chosen again after every reload of the definitions: the home screen is often created
 * while they are still loading (no fields yet), and it showed dashes until the app was restarted.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveHomeStatusUseCase(private val obd: ObdRepository, private val catalog: FieldCatalog) {
    operator fun invoke(): Flow<HomeStatus> = catalog.changes.flatMapLatest { observeLoaded() }

    /** The values of the fields the loaded definitions have. */
    private fun observeLoaded(): Flow<HomeStatus> {
        val sids = Item.entries.associateWith { item -> item.sids.firstOrNull { catalog.exists(it) } }
        return obd.observe(sids.values.filterNotNull().distinct(), INTERVAL).map { values ->
            fun value(item: Item) = sids[item]?.let { values[it] } ?: Double.NaN
            HomeStatus(
                userSoc = value(Item.USER_SOC),
                range = value(Item.RANGE),
                stateOfHealth = value(Item.STATE_OF_HEALTH),
                auxVoltage = value(Item.AUX_VOLTAGE),
                plugged = value(Item.PLUG).takeIf { it.isFinite() }?.let { it > 0 },
            )
        }
    }

    /** The values of the card and the fields they may come from, the preferred one first. */
    enum class Item(vararg val sids: String) {
        USER_SOC("42e.0"),
        RANGE("654.42"),
        STATE_OF_HEALTH("658.33", "7ec.623206.24"),
        AUX_VOLTAGE("7ec.622005.24"),
        PLUG("654.2"),
    }

    companion object {
        /** The card refreshes slowly: it must not load the poller of a parked car. */
        const val INTERVAL = 5_000
    }
}
