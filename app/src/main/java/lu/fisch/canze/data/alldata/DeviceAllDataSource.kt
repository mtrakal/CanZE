package lu.fisch.canze.data.alldata

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.data.dtc.AssetEcuDefinitions
import lu.fisch.canze.data.dtc.EcuDefinitions
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.alldata.AllDataSource
import lu.fisch.canze.domain.alldata.EcuFrame
import lu.fisch.canze.domain.alldata.QueryEcu
import lu.fisch.canze.domain.obd.FrameId

/**
 * [AllDataSource] over the definition singletons ([EcuDefinitions], the same ECU list and loading
 * as the DTC screen, without DTC texts) and the current [Device].
 */
class DeviceAllDataSource(
    private val device: () -> Device?,
    private val definitions: EcuDefinitions = AssetEcuDefinitions,
    private val loadedFrames: () -> List<Frame?> = { Frames.instance.allFrames.toList() },
    private val registerApplicationFields: () -> Unit = {},
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : AllDataSource {

    override fun ecus(): List<QueryEcu> = definitions.diagnosableEcus().map { it.toQueryEcu() }

    override fun findEcu(mnemonic: String): QueryEcu? = definitions.findEcu(mnemonic)?.toQueryEcu()

    override fun loadEcu(ecu: QueryEcu): Boolean {
        val definition = definitions.findEcu(ecu.mnemonic) ?: return false
        return definitions.loadEcu(definition, withDtcs = false)
    }

    override fun frames(): List<EcuFrame> = loadedFrames().filterNotNull().map(::DefinedFrame)

    override fun hasField(sid: String): Boolean = definitions.hasField(sid)

    override fun hasFrame(frame: FrameId): Boolean = definitions.hasFrame(frame)

    override fun initDevice(): Boolean = device()?.initDevice(1) == true

    override val isPh2: Boolean
        get() = definitions.isPh2

    override suspend fun stopPoller(): Boolean = withContext(io) {
        val current = device()
        current?.stopAndJoin()
        current?.isConnected == true
    }

    override suspend fun restart() = withContext(io) {
        definitions.loadCar()
        val current = device()
        if (current != null) {
            current.initConnection()
            registerApplicationFields()
        }
    }

    private class DefinedFrame(private val frame: Frame) : EcuFrame {
        override val id = FrameId(frame.fromId, frame.responseId)
        override val isSubframe = frame.containingFrame != null

        override fun fieldLines(error: String): List<String> = frame.allFields.map { it.getDebugValue(error) }
    }

    private fun Ecu.toQueryEcu() = QueryEcu(mnemonic, name, renaultId, fromId, startDiag, sessionRequired)
}
