package lu.fisch.canze.domain.obd

/** Test double: the frames in [frames] are defined (their fields carry fixed values). */
class FakeFrameDefinitions : FrameDefinitions {
    val frames = mutableMapOf<FrameId, DefinedFrame>()

    /** Defines [frame] with [fields], named as the app names it ("7ec.6180"). */
    fun define(frame: FrameId, vararg fields: FrameField) {
        frames[frame] = DefinedFrame(Integer.toHexString(frame.canId) + "." + frame.responseId, fields.toList())
    }

    override fun find(frame: FrameId): DefinedFrame? = frames[frame]
}

/** Test double: records the calls in [calls]. */
class FakePollerControl(override var hasDevice: Boolean = true, var initialises: Boolean = true) : PollerControl {
    val calls = mutableListOf<String>()

    override suspend fun stop() {
        calls += "stop"
    }

    override suspend fun initDevice(): Boolean {
        calls += "initDevice"
        return initialises
    }

    override suspend fun restart() {
        calls += "restart"
    }
}
