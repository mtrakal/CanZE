package lu.fisch.canze.domain.obd

/** What the field definitions of the current car say about a field, without reading it. */
interface FieldCatalog {
    /** The car's definitions have a field with this SID (it may still be marked not available). */
    fun exists(sid: String): Boolean

    /** The unit of the field as shown ("km" becomes "mi" in miles mode); "" for an unknown SID. */
    fun unit(sid: String): String

    /** Name, unit and decimals of the field; null for an unknown SID. */
    fun info(sid: String): FieldInfo?
}

/** How a field describes itself (`Field.name`, `getUnit()`, `decimals`). */
data class FieldInfo(val name: String?, val unit: String, val decimals: Int)
