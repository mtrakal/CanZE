package lu.fisch.canze.data.obd

import kotlinx.coroutines.flow.Flow
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.domain.obd.FieldCatalog
import lu.fisch.canze.domain.obd.FieldInfo

/** [FieldCatalog] over the loaded `Fields` definitions. */
class FieldsCatalog(override val changes: Flow<Unit>, private val findField: (String) -> Field? = { Fields.instance.getBySID(it) }) : FieldCatalog {
    override fun exists(sid: String): Boolean = findField(sid) != null

    override fun unit(sid: String): String = findField(sid)?.getUnit().orEmpty()

    override fun info(sid: String): FieldInfo? = findField(sid)?.let { FieldInfo(it.name, it.getUnit(), it.decimals) }
}
