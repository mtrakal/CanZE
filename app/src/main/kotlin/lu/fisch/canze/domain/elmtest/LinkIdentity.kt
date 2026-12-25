package lu.fisch.canze.domain.elmtest

import androidx.compose.runtime.Immutable
import java.security.MessageDigest
import java.util.Locale
import kotlinx.serialization.Serializable

/**
 * What the link tells about the dongle's hardware, for the dongle statistics: the model, not the unit.
 *
 * - [macPrefix]: the OUI of the Bluetooth address (the registered maker of the module), null for a random address;
 * - [unitHash]: a one way hash of the whole address, to tell repeated tests of one dongle apart (the address
 *   cannot be read back from it);
 * - [services]: the GATT services of a BLE dongle (short form for the Bluetooth base UUIDs);
 * - [manufacturer] … [software]: the BLE Device Information service, or the USB strings;
 * - [usbVendorId], [usbProductId]: the USB converter (FTDI, CH340, CP2102 …).
 */
@Immutable
@Serializable
data class LinkIdentity(
    val macPrefix: String? = null,
    val unitHash: String? = null,
    val services: List<String> = emptyList(),
    val manufacturer: String? = null,
    val model: String? = null,
    val firmware: String? = null,
    val hardware: String? = null,
    val software: String? = null,
    val usbVendorId: Int? = null,
    val usbProductId: Int? = null,
) {
    /** One line for the ELM test screen and the log. */
    fun summary(): String = listOfNotNull(
        macPrefix?.let { "OUI $it" },
        unitHash?.let { "unit $it" },
        services.takeIf { it.isNotEmpty() }?.joinToString(",", "services "),
        manufacturer?.let { "maker $it" },
        model?.let { "model $it" },
        firmware?.let { "firmware $it" },
        hardware?.let { "hw $it" },
        software?.let { "sw $it" },
        usbVendorId?.let { String.format(Locale.ROOT, "USB %04x:%04x", it, usbProductId ?: 0) },
    ).joinToString(", ").ifEmpty { "nothing known" }

    companion object {
        private val MAC = Regex("([0-9A-F]{2}:){5}[0-9A-F]{2}")
        private const val SALT = "canze-dongle-statistics:"
        private const val HASH_CHARS = 16
        private const val OUI_CHARS = 8
        private const val LOCALLY_ADMINISTERED = 0x02
        private const val HEX = 16
        private const val BASE_UUID_END = "-0000-1000-8000-00805f9b34fb"
        private val SHORT_UUID = 4 until 8

        /** The prefix and the hash of [address] (`AA:BB:CC:DD:EE:FF`, also with a `BLE:` prefix); none for anything else. */
        fun ofMac(address: String?): LinkIdentity {
            val mac = address?.uppercase(Locale.ROOT)?.substringAfterLast("BLE:")?.trim()
            if (mac == null || !MAC.matches(mac)) return LinkIdentity()
            // a locally administered (random) address has no maker
            val random = mac.substring(0, 2).toInt(HEX) and LOCALLY_ADMINISTERED != 0
            return LinkIdentity(macPrefix = mac.take(OUI_CHARS).takeUnless { random }, unitHash = hash(mac))
        }

        private fun hash(mac: String): String = MessageDigest.getInstance("SHA-256").digest((SALT + mac).toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(HASH_CHARS)

        /** `0000fff0-0000-1000-8000-00805f9b34fb` → `FFF0`, other UUIDs as they are. */
        fun shortUuid(uuid: String): String {
            val lower = uuid.lowercase(Locale.ROOT)
            val base = lower.startsWith("0000") && lower.endsWith(BASE_UUID_END)
            return if (base) lower.substring(SHORT_UUID).uppercase(Locale.ROOT) else lower
        }
    }
}
