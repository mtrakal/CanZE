package lu.fisch.canze.domain.elmtest

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlinx.serialization.Serializable

/**
 * What the link tells about the dongle's hardware, for the dongle statistics: the model, not the unit.
 *
 * Nothing is taken from the Bluetooth address: cheap dongles make their addresses up (no registered maker prefix,
 * another address for BLE than for Classic), so it identifies neither the model nor the unit.
 *
 * - [services]: the GATT services of a BLE dongle (short form for the Bluetooth base UUIDs);
 * - [manufacturer] … [software]: the BLE Device Information service, or the USB strings;
 * - [usbVendorId], [usbProductId]: the USB converter (FTDI, CH340, CP2102 …).
 */
@Immutable
@Serializable
data class LinkIdentity(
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
        services.takeIf { it.isNotEmpty() }?.joinToString(",", "services "),
        manufacturer?.let { "maker $it" },
        model?.let { "model $it" },
        firmware?.let { "firmware $it" },
        hardware?.let { "hw $it" },
        software?.let { "sw $it" },
        usbVendorId?.let { String.format(Locale.ROOT, "USB %04x:%04x", it, usbProductId ?: 0) },
    ).joinToString(", ").ifEmpty { "nothing known" }

    companion object {
        private const val BASE_UUID_END = "-0000-1000-8000-00805f9b34fb"
        private val SHORT_UUID = 4 until 8

        /** `0000fff0-0000-1000-8000-00805f9b34fb` → `FFF0`, other UUIDs as they are. */
        fun shortUuid(uuid: String): String {
            val lower = uuid.lowercase(Locale.ROOT)
            val base = lower.startsWith("0000") && lower.endsWith(BASE_UUID_END)
            return if (base) lower.substring(SHORT_UUID).uppercase(Locale.ROOT) else lower
        }
    }
}
