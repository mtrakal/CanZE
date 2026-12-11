package lu.fisch.canze.domain.ddt

import androidx.compose.runtime.Immutable
import lu.fisch.canze.domain.obd.EcuAddress

/*
 * The ECU definitions of DDT4All (one JSON file per ECU and software version): requests with their
 * bytes and the data items in them. Field names and meaning follow DDT4All's `ecu_data.py`.
 */

/**
 * How a value is coded: [bits] wide; [scaled] values are `(raw * step + offset) / divideBy`,
 * other values are shown as their [list] entry (or as hex); [ascii] values are text of [bytes]
 * characters. [signed] values are two's complement.
 */
@Immutable
data class DdtData(
    val name: String,
    val bits: Int = Byte.SIZE_BITS,
    val bytes: Int = 1,
    val scaled: Boolean = false,
    val signed: Boolean = false,
    val ascii: Boolean = false,
    val step: Double = 1.0,
    val offset: Double = 0.0,
    val divideBy: Double = 1.0,
    val unit: String = "",
    val list: Map<Long, String> = emptyMap(),
    val comment: String = "",
)

/**
 * Where a [DdtData] sits in a request or its answer: [firstByte] counts from 1 (the service byte),
 * [bitOffset] from the highest bit of that byte (big endian) or from the lowest bit of the bytes
 * (little endian). [littleEndian] null takes the ECU's byte order.
 */
@Immutable
data class DdtItem(val data: String, val firstByte: Int, val bitOffset: Int = 0, val littleEndian: Boolean? = null)

/**
 * One request: [sent] is the request (hex, with default values in it for the [sentItems]), a
 * positive answer starts with [reply] and has at least [minBytes] bytes. [manual] requests change
 * something in the ECU (writes, routines) and are never sent without the user asking.
 */
@Immutable
data class DdtRequest(
    val name: String,
    val sent: String,
    val reply: String,
    val minBytes: Int = 0,
    val received: List<DdtItem> = emptyList(),
    val sentItems: List<DdtItem> = emptyList(),
    val manual: Boolean = false,
)

/** An ECU definition: its address on the bus, byte order, requests and data by name. */
@Immutable
data class DdtEcu(
    val name: String,
    val address: EcuAddress,
    val littleEndian: Boolean = false,
    val requests: List<DdtRequest> = emptyList(),
    val data: Map<String, DdtData> = emptyMap(),
) {
    fun request(name: String): DdtRequest? = requests.firstOrNull { it.name == name }
}

/** A decoded value. */
@Immutable
sealed interface DdtValue {
    /** A scaled number in [unit]. */
    data class Number(val value: Double, val unit: String = "") : DdtValue

    /** The entry [text] of a value list for [raw]. */
    data class Listed(val raw: Long, val text: String) : DdtValue

    data class Text(val text: String) : DdtValue

    /** A raw value without scaling or list entry, as hex. */
    data class Raw(val raw: Long, val hex: String) : DdtValue
}
