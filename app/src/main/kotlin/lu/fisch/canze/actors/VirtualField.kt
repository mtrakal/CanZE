package lu.fisch.canze.actors

import lu.fisch.canze.interfaces.FieldListener
import lu.fisch.canze.interfaces.VirtualFieldAction

/**
 * Created by robertfisch on 15.11.2015.
 */
// Fields.addVirtualFieldCommon only creates virtual fields once frame 0x800 exists
class VirtualField(responseId: String?, dependantFields: HashMap<String?, Field?>, decimals: Int, unit: String?, virtualFieldAction: VirtualFieldAction?) :
    Field("", Frames.instance.getById(0x800)!!, 24.toShort(), 31.toShort(), 1.0, 0, 0, unit ?: "", responseId, 0.toShort(), null, null),
    FieldListener {
    // the list of fields this field depends on
    private val dependantFields: HashMap<String?, Field?>

    // the method to be executed for the calculation of this field
    private val virtualFieldAction: VirtualFieldAction?

    init {
        // virtual frame added in the initialization block
        // super(Frames.getInstance().createVirtualIfNotExists(id), 0, 0, 1, 1, 0, unit, "", "", 0);
        // We're creating a new Field, frame 800, bit position 24-31, resolution 1, decimals 0, offset 0, given unit, empty requestId, given responseId, generic car
        // register dependant listeners
        for (field in dependantFields.values) {
            if (field != null) field.addListener(this)
        }

        this.dependantFields = dependantFields
        this.virtualFieldAction = virtualFieldAction
        this.isVirtual = true
        this.setUnit(unit ?: "")
        this.decimals = decimals
    }

    override fun onFieldUpdateEvent(field: Field) {
        if (virtualFieldAction != null) {
            setValue(virtualFieldAction.updateValue(dependantFields))
        }
    }

    override fun removeListener(fieldListener: FieldListener?) {
        // remove our listener
        super.removeListener(fieldListener)

        // remove listeners to dependant listeners
        for (field in dependantFields.values) {
            fieldListeners.remove(this)
        }
    }

    val fields: List<Field>
        get() = dependantFields.values.filterNotNull()
}
