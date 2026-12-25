package lu.fisch.canze.domain.elmtest

import kotlinx.serialization.Serializable

/** Where a speed test ran: the app, the car, the phone and the dongle (its type and Bluetooth name, never its address). */
@Serializable
data class DongleReportInfo(
    val appVersion: String,
    /** The `CarInfo.CAR_*` value, null before a car is picked. */
    val car: Int?,
    /** The dongle type of the settings (`ELM327`, `ELM327Ble`, `ELM327Wifi`, `USB`). */
    val connection: String,
    /** The Bluetooth name of the dongle (it tells the model), null for WiFi and USB. */
    val dongleName: String?,
    val phone: String,
    val androidSdk: Int,
) {
    /** This info with [dongleName] cleaned by [dongleNameOf] (reports written before the cleaning). */
    fun withoutAddress(): DongleReportInfo = copy(dongleName = dongleNameOf(dongleName))

    companion object {
        private val MAC = Regex("(?i)\\b([0-9a-f]{2}[:-]){5}[0-9a-f]{2}\\b")

        /**
         * The Bluetooth name of a stored dongle without its address: the settings keep `name\naddress`
         * (and the address is no use for the statistics, cheap dongles make it up). Null when nothing is left.
         */
        fun dongleNameOf(stored: String?): String? = stored?.lineSequence()?.firstOrNull()?.replace(MAC, "")?.trim()?.ifEmpty { null }
    }
}

/**
 * One speed test of a dongle, kept on the phone to be sent later: the statistics per dongle model
 * (how fast it answers, how much of the bus it passes) are meant to help choosing a dongle.
 * [schema] goes up when the fields change.
 */
@Serializable
data class DongleReport(val timeMs: Long, val info: DongleReportInfo, val speed: DongleSpeed, val schema: Int = SCHEMA) {
    companion object {
        /** 2: the dongle identity (at@2, sti, stdi, link hardware); 3: nothing from the Bluetooth address. */
        const val SCHEMA = 3
    }
}

/** The speed tests not sent yet, newest first. */
interface DongleReports {
    fun list(): List<DongleReport>

    fun add(report: DongleReport)

    /** The reports up to [timeMs] were sent. */
    fun removeUpTo(timeMs: Long)
}

/** Turns a measured [DongleSpeed] into a [DongleReport] and keeps it in [reports]. */
class DongleSpeedRecorder(
    private val reports: DongleReports,
    private val info: () -> DongleReportInfo,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun record(speed: DongleSpeed): DongleReport = DongleReport(clock(), info(), speed).also(reports::add)
}
