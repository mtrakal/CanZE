package lu.fisch.canze.domain.tires

import androidx.compose.runtime.Immutable

/** The wheels in the order the TPMS sensor ids are read and written (the BCM's order). */
enum class Wheel { FRONT_LEFT, FRONT_RIGHT, REAR_RIGHT, REAR_LEFT }

/**
 * The tire values of the tires screen, each the last value received (null before the first one):
 * raw codes, the screen turns them into texts.
 */
@Immutable
data class TiresStatus(
    /** TPMS state: 0 no TPMS, 1 TPMS present (sensor ids can be read and written). */
    val tpmsState: Int? = null,
    /** 0 OK, 1 not OK. */
    val misadaption: Int? = null,
    /** State code per wheel (index into `list_TireStatus`; above 1 is an alarm). */
    val states: Map<Wheel, Int> = emptyMap(),
    /** Pressure per wheel in mbar (3499 and more: no value). */
    val pressures: Map<Wheel, Int> = emptyMap(),
    /** The field that changed last (the debug line shows it, as `TiresActivity`). */
    val lastUpdatedSid: String? = null,
)

/** The sensor id sets A and B in the CanZE folder (`_TiresA.csv`, `_TiresB.csv`). */
interface TpmsSets {
    /** The four ids of [set] (as written, in [Wheel] order). */
    fun load(set: String): TpmsSetResult

    fun save(set: String, ids: List<String>): TpmsSetResult
}

sealed interface TpmsSetResult {
    data class Loaded(val ids: List<String>) : TpmsSetResult

    data object Saved : TpmsSetResult

    data class CantAccess(val fileName: String) : TpmsSetResult

    data class WrongFormat(val fileName: String) : TpmsSetResult
}
