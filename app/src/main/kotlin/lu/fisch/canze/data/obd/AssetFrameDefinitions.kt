package lu.fisch.canze.data.obd

import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.domain.obd.DefinedFrame
import lu.fisch.canze.domain.obd.FrameDefinitions
import lu.fisch.canze.domain.obd.FrameField
import lu.fisch.canze.domain.obd.FrameId

/** [FrameDefinitions] over the app-wide `Frames` singleton (whatever definitions are loaded right now). */
object AssetFrameDefinitions : FrameDefinitions {
    override fun find(frame: FrameId): DefinedFrame? {
        val responseId = frame.responseId
        val defined: Frame = (if (responseId == null) Frames.instance.getById(frame.canId) else Frames.instance.getById(frame.canId, responseId))
            ?: return null
        return DefinedFrame(
            defined.fromIdHex + "." + defined.responseId,
            defined.allFields.map { FrameField(it.getFrom(), it.getTo(), it.isString, it.stringValue.orEmpty(), it.getValue()) },
        )
    }
}
