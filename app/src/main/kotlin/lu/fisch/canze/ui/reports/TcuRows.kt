package lu.fisch.canze.ui.reports

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import lu.fisch.canze.R
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.reports.TcuInspectionUseCase
import lu.fisch.canze.domain.reports.TcuReport

/* The rows of the TCU / SIM report. */

@Composable
internal fun tcuRows(report: TcuReport): List<ReportRow> {
    val none = stringResource(R.string.reports_no_value)
    val title = stringResource(R.string.reports_tcu_title)
    val noAnswer = stringResource(R.string.reports_charging_no_answer)
    return if (report.reachable) {
        TcuInspectionUseCase.KEYS.map { key ->
            ReportRow(stringResource(TCU_LABELS.getValue(key)), report.values[key]?.let { tcuText(key, it) }?.ifEmpty { none } ?: none)
        }
    } else {
        listOf(ReportRow(title, noAnswer, report.failure.orEmpty()))
    }
}

/** A TCU value as text: the IP address dotted, other numbers as hex. */
private fun tcuText(key: String, value: DdtValue): String = when (value) {
    is DdtValue.Text -> value.text
    is DdtValue.Raw -> if (key == "ip") ipAddress(value.raw) else value.hex
    is DdtValue.Listed -> value.text
    is DdtValue.Number -> value.value.toString()
}

/** An IPv4 address held in 32 bits, highest byte first. */
private fun ipAddress(raw: Long): String = (IP_BYTES - 1 downTo 0).joinToString(".") { ((raw shr (it * Byte.SIZE_BITS)) and BYTE_MASK).toString() }

private const val IP_BYTES = 4
private const val BYTE_MASK = 0xffL

private val TCU_LABELS = mapOf(
    "vin" to R.string.reports_tcu_vin,
    "software" to R.string.reports_tcu_software,
    "software_version" to R.string.reports_tcu_software_version,
    "hardware" to R.string.reports_tcu_hardware,
    "imei" to R.string.reports_tcu_imei,
    "phone" to R.string.reports_tcu_phone,
    "network" to R.string.reports_tcu_network,
    "registered" to R.string.reports_tcu_registered,
    "apn" to R.string.reports_tcu_apn,
    "sms_center" to R.string.reports_tcu_sms_center,
    "backend_url" to R.string.reports_tcu_backend_url,
    "ip" to R.string.reports_tcu_ip,
    "wifi" to R.string.reports_tcu_wifi,
)

/** Every TCU key has a label (checked by the tests). */
internal fun hasTcuLabel(key: String): Boolean = key in TCU_LABELS
