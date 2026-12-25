package lu.fisch.canze.domain.elmtest

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** The round trip of [requests] short commands (`ati`), each waiting for its answer. */
@Immutable
@Serializable
data class SmallSpeed(val requests: Int, val answered: Int, val ms: Long, val bytes: Int) {
    val msPerRequest: Double get() = ms.toDouble() / requests.coerceAtLeast(1)
    val requestsPerSecond: Double get() = requests * MS_PER_SECOND / ms.coerceAtLeast(1)
    val bytesPerSecond: Double get() = bytes * MS_PER_SECOND / ms.coerceAtLeast(1)
}

/** One run over the whole bus (`atma`), with or without [spaces] in the frames; [said] is the dongle's last word (BUFFERFULL). */
@Immutable
@Serializable
data class BusSpeed(val spaces: Boolean, val frames: Int, val bytes: Int, val ms: Long, val bufferFull: Boolean, val said: String? = null) {
    val framesPerSecond: Double get() = frames * MS_PER_SECOND / ms.coerceAtLeast(1)
    val bytesPerSecond: Double get() = bytes * MS_PER_SECOND / ms.coerceAtLeast(1)
    val bytesPerFrame: Double get() = if (frames == 0) 0.0 else bytes.toDouble() / frames
}

/** What limits a dongle on the whole bus. */
@Serializable
enum class SpeedLimit {
    /** No BUFFER FULL: the dongle keeps up with the bus. */
    KEEPS_UP,

    /** Longer frames (spaces) cost frames: the link (UART, Bluetooth) is the limit. */
    LINK,

    /** Longer frames cost no frames: the dongle firmware is the limit. */
    FIRMWARE,
}

/**
 * The speed test of an ELM327 over [link] (`BLE`, `BT`, `WiFi`, `USB`).
 *
 * Who it is: [elmVersion] (`ati`), [description] (`at@1`), [deviceId] (`at@2`), [stVersion] and [stDevice]
 * (`sti`, `stdi` of an STN chip; `?` from a plain ELM327 or a clone) and what the link tells ([hardware]).
 * How fast: the round trip ([small]) and the whole bus ([withoutSpaces], [withSpaces]; no frames without
 * bus traffic), [limit] when both saw frames.
 */
@Immutable
@Serializable
data class DongleSpeed(
    val link: String,
    val elmVersion: String,
    val description: String,
    val small: SmallSpeed,
    val withoutSpaces: BusSpeed,
    val withSpaces: BusSpeed,
    val limit: SpeedLimit?,
    val deviceId: String = "",
    val stVersion: String = "",
    val stDevice: String = "",
    val hardware: LinkIdentity = LinkIdentity(),
) {
    /** The bus was measured (a car with the ignition on). */
    val busMeasured: Boolean get() = withoutSpaces.frames > 0
}

private const val MS_PER_SECOND = 1000.0
