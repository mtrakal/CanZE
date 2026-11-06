package lu.fisch.canze.adapters

import lu.fisch.canze.actors.Field

/**
 * Created by robert.fisch on 16.03.17.
 */
class LoggerField(val field: Field, val interval: Int) {
    override fun equals(o: Any?): Boolean {
        if (this === o) return true
        if (o !is LoggerField) return false

        val that = o

        //if (interval != that.interval) return false;
        return if (field != null) (field == that.field) else that.field == null
    }

    override fun hashCode(): Int {
        return if (field != null) field.hashCode() else 0
    }
}
