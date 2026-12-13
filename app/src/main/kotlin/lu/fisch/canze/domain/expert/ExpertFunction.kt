package lu.fisch.canze.domain.expert

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.ddt.DdtCodec
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtItem
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.obd.EcuAddress

/**
 * A value in a data identifier record, as the DDT definitions place a setting: it starts in [byte]
 * (index in the record, after the `62xxxx` echo), [offset] bits from the most significant bit
 * (DDT4All "bitoffset", big endian), [count] bits wide (also across bytes, up to 32; 32 bits read as a signed Int).
 * Read and written with the [DdtCodec] of the DDT engine.
 */
@Immutable
data class ConfigBits(val byte: Int, val offset: Int, val count: Int) {
    init {
        require(byte >= 0 && offset in 0 until Byte.SIZE_BITS && count in 1..MAX_BITS) { "bits outside of the record" }
    }

    private val item: DdtItem get() = DdtItem(DATA, firstByte = byte + 1, bitOffset = offset)
    private val data: DdtData get() = DdtData(DATA, bits = count)

    /** The value of these bits in [record]; the record must hold them. */
    fun read(record: List<Int>): Int = requireNotNull(DdtCodec.raw(record, item, data)) { "record too short" }.toInt()

    /** [record] with these bits set to [value], the other bits unchanged. */
    fun write(record: List<Int>, value: Int): List<Int> = requireNotNull(DdtCodec.put(record, item, data, value.toLong())) { "record too short" }

    private companion object {
        const val DATA = "value"
        const val MAX_BITS = 32
    }
}

/** One value a setting can have; [dangerous] values need a warning before they are written. */
@Immutable
data class ExpertOption(val value: Int, val key: String, val dangerous: Boolean = false)

/** A setting in the record of an [ExpertFunction]; only [writable] ones can be changed. */
@Immutable
data class ExpertField(val key: String, val bits: ConfigBits, val options: List<ExpertOption>, val writable: Boolean = false)

/**
 * Values to set at once ("enable Android Auto"), keyed by [ExpertField.key]. With [fromDid] the
 * values are read from that record of the same ECU instead (same layout): "reset the service
 * reminder" copies the configured interval into the countdown.
 */
@Immutable
data class ExpertPreset(val key: String, val values: Map<String, Int> = emptyMap(), val fromDid: String? = null)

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
    /** Functions of one group (one setting each, say) share a heading and text on the screen. */
    val group: String? = null,
    /**
     * The ECU versions the layout was checked for: those of the DDT4All definition it comes from and
     * ones tested in a car. On another version the same DID may hold something else: a write warns.
     */
    val versions: List<EcuIdent> = emptyList(),
) {
    /** True if [ident] is one of the [versions]. */
    fun verified(ident: EcuIdent?): Boolean = ident != null && versions.any { it.sameAs(ident) }
}
