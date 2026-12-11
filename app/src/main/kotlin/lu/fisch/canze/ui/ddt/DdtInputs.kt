package lu.fisch.canze.ui.ddt

import java.util.Locale
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtValue

/** A decoded value as text: numbers without trailing zeros, list entries with their raw value. */
fun ddtText(value: DdtValue): String = when (value) {
    is DdtValue.Number -> plain(value.value).let { if (value.unit.isEmpty()) it else "$it ${value.unit}" }
    is DdtValue.Listed -> "${value.text} (${value.raw})"
    is DdtValue.Text -> value.text
    is DdtValue.Raw -> "0x${value.hex}"
}

/** [value] as the editor shows it: numbers plain, list entries by their raw value, raw values in hex. */
fun inputText(value: DdtValue): String = when (value) {
    is DdtValue.Number -> plain(value.value)
    is DdtValue.Listed -> value.raw.toString()
    is DdtValue.Text -> value.text
    is DdtValue.Raw -> value.hex
}

/** The value the user typed for [data] (as [inputText] shows it); null if it is not one. */
fun inputValue(data: DdtData, text: String): DdtValue? {
    val trimmed = text.trim()
    return when {
        data.ascii -> DdtValue.Text(text).takeIf { text.length <= data.bytes }
        data.scaled -> trimmed.replace(',', '.').toDoubleOrNull()?.let { DdtValue.Number(it, data.unit) }
        data.list.isNotEmpty() -> trimmed.toLongOrNull()?.let { raw -> data.list[raw]?.let { DdtValue.Listed(raw, it) } }
        else -> trimmed.removePrefix("0x").toLongOrNull(HEX)?.let { DdtValue.Raw(it, trimmed.removePrefix("0x").uppercase(Locale.ROOT)) }
    }
}

private fun plain(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()

private const val HEX = 16
