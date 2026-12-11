package lu.fisch.canze.data.ddt

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtItem
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.obd.EcuAddress

/** Reads an ECU definition in the JSON format of DDT4All (`ecu.zip`, one file per ECU and version). */
object DdtJsonParser {
    private const val HEX = 16
    private val json = Json { ignoreUnknownKeys = true }

    /** The ECU of [text]; throws [IllegalArgumentException] for JSON that is no DDT4All ECU. */
    fun parse(text: String): DdtEcu {
        val root = json.parseToJsonElement(text).jsonObject
        val obd = root.obj("obd")
        val toId = obd?.string("send_id")?.toIntOrNull(HEX)
        val fromId = obd?.string("recv_id")?.toIntOrNull(HEX)
        require(toId != null && fromId != null) { "no CAN ids in the obd section" }
        val name = root.string("ecuname").orEmpty()
        return DdtEcu(
            name = name,
            address = EcuAddress(name, toId, fromId),
            littleEndian = root.string("endian") == LITTLE,
            requests = root["requests"]?.jsonArray?.map { request(it.jsonObject) }.orEmpty(),
            data = root.obj("data")?.mapValues { (key, value) -> data(key, value.jsonObject) }.orEmpty(),
        )
    }

    private fun request(o: JsonObject) = DdtRequest(
        name = o.string("name").orEmpty(),
        sent = o.string("sentbytes").orEmpty().lowercase(Locale.ROOT),
        reply = o.string("replybytes").orEmpty().lowercase(Locale.ROOT),
        minBytes = o.int("minbytes") ?: 0,
        received = items(o.obj("receivebyte_dataitems")),
        sentItems = items(o.obj("sendbyte_dataitems")),
        manual = o.bool("manualsend") ?: false,
    )

    private fun items(o: JsonObject?): List<DdtItem> = o.orEmpty().entries.map { (name, value) ->
        val item = value.jsonObject
        DdtItem(
            data = name,
            firstByte = item.int("firstbyte") ?: 0,
            bitOffset = item.int("bitoffset") ?: 0,
            littleEndian = when (item.string("endian")) {
                LITTLE -> true
                BIG -> false
                else -> null
            },
        )
    }

    private fun data(name: String, o: JsonObject) = DdtData(
        name = name,
        bits = o.int("bitscount") ?: Byte.SIZE_BITS,
        bytes = o.int("bytescount") ?: 1,
        scaled = o.bool("scaled") ?: false,
        signed = o.bool("signed") ?: false,
        ascii = o.bool("bytesascii") ?: false,
        step = o.double("step") ?: 1.0,
        offset = o.double("offset") ?: 0.0,
        divideBy = o.double("divideby") ?: 1.0,
        unit = o.string("unit").orEmpty(),
        list = o.obj("lists")?.entries?.mapNotNull { (k, v) -> k.toLongOrNull()?.let { it to (v as? JsonPrimitive)?.content.orEmpty() } }?.toMap().orEmpty(),
        comment = o.string("comment").orEmpty(),
    )

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.primitive(key: String): JsonPrimitive? = this[key] as? JsonPrimitive

    private fun JsonObject.string(key: String): String? = primitive(key)?.content

    private fun JsonObject.int(key: String): Int? = primitive(key)?.intOrNull

    private fun JsonObject.double(key: String): Double? = primitive(key)?.doubleOrNull

    private fun JsonObject.bool(key: String): Boolean? = primitive(key)?.booleanOrNull

    private const val LITTLE = "Little"
    private const val BIG = "Big"
}
