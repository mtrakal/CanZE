package lu.fisch.canze.domain.settings

/**
 * Bit flags in the option property of a field (`actors.Field`): the value type and the
 * self-propelled flag. The car bits are in `lu.fisch.canze.domain.car.CarInfo`.
 */
object FieldOptions {
    const val FIELD_TYPE_MASK: Short = 0x700

    // public static final short FIELD_TYPE_UNSIGNED = 0x000;
    const val FIELD_TYPE_SIGNED: Short = 0x100
    const val FIELD_TYPE_STRING: Short = 0x200
    const val FIELD_TYPE_HEXSTRING: Short = 0x400
    const val FIELD_SELFPROPELLED: Short = 0x800
}
