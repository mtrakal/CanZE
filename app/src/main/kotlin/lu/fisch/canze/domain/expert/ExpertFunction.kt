package lu.fisch.canze.domain.expert

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.EcuAddress

/**
 * Bits of one byte of a data identifier record, as the DDT definitions place a setting: [byte] is
 * the index in the record (after the `62xxxx` echo), [offset] counts from the most significant bit
 * (DDT4All "bitoffset", big endian) and [count] bits wide.
 */
@Immutable
data class ConfigBits(val byte: Int, val offset: Int, val count: Int) {
    init {
        require(offset >= 0 && count >= 1 && offset + count <= Byte.SIZE_BITS) { "bits outside of the byte" }
    }

    private val shift: Int get() = Byte.SIZE_BITS - offset - count
    private val mask: Int get() = ((1 shl count) - 1) shl shift

    /** The value of these bits in [record]. */
    fun read(record: List<Int>): Int = (record[byte] and mask) shr shift

    /** [record] with these bits set to [value], the other bits unchanged. */
    fun write(record: List<Int>, value: Int): List<Int> =
        record.toMutableList().also { it[byte] = (it[byte] and mask.inv()) or ((value shl shift) and mask) }
}

/** One value a setting can have; [dangerous] values need a warning before they are written. */
@Immutable
data class ExpertOption(val value: Int, val key: String, val dangerous: Boolean = false)

/** A setting in the record of an [ExpertFunction]; only [writable] ones can be changed. */
@Immutable
data class ExpertField(val key: String, val bits: ConfigBits, val options: List<ExpertOption>, val writable: Boolean = false)

/** Values to set at once ("enable Android Auto"), keyed by [ExpertField.key]. */
@Immutable
data class ExpertPreset(val key: String, val values: Map<String, Int>)

/** How the dongle has to be connected to reach the ECU. */
enum class ExpertCable {
    /** The usual OBD cable (vehicle CAN). */
    STANDARD,

    /** The multimedia CAN: dongle pin 6 to car pin 13, dongle pin 14 to car pin 12. */
    MULTIMEDIA,
}

/**
 * A configuration an expert can read and change: the [fields] of the record [did] of the ECU at
 * [ecu]. Every write reads the record first, keeps it as a backup, writes and reads it back.
 * [key] is stable text (backups refer to it), never change it.
 */
@Immutable
data class ExpertFunction(
    val key: String,
    val ecu: EcuAddress,
    /** The data identifier, hex ("6c6f"): read with `22`, written with `2e`. */
    val did: String,
    /** Bytes of the record (without the echo); a shorter answer is refused. */
    val length: Int,
    val fields: List<ExpertField>,
    val cable: ExpertCable = ExpertCable.STANDARD,
    val presets: List<ExpertPreset> = emptyList(),
    /** The cars the ECU definitions were checked for. */
    val cars: Set<Car> = Car.entries.filter { it.isZoePh1 }.toSet(),
)
