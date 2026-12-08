package lu.fisch.canze.domain.obd

/**
 * The frame definitions of the car (the `Frames` loaded from the assets), for screens that decode
 * one-off answers themselves: [ObdRepository.request] with `updateFields = true` decodes an answer
 * into the fields of its frame, [find] then reads them.
 */
interface FrameDefinitions {
    /** The frame as defined for the car, with the current values of its fields; null if it has none. */
    fun find(frame: FrameId): DefinedFrame?
}

/** A defined frame: [name] as the screens show it ("7ec.6180": `fromIdHex.responseId`), its fields in order. */
data class DefinedFrame(val name: String, val fields: List<FrameField>)

/**
 * One field of a frame: its bit range [from]..[to] in the answer and its current value, [text]
 * for a text field (`isString`, "" while there is none).
 */
data class FrameField(val from: Int, val to: Int, val isString: Boolean, val text: String, val value: Double)
