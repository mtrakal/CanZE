package lu.fisch.canze.domain.obd

/**
 * A field value with what its definition says about showing it: [decimals] for a number and, for a
 * field with a value list, [listEntry] of the value ("1:Enable"; "" when the value is not in the
 * list or there is none yet). [listEntry] is null for fields without a list.
 */
data class FieldReading(val value: Double, val decimals: Int = 0, val listEntry: String? = null)
