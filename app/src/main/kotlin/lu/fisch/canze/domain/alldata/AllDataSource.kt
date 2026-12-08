package lu.fisch.canze.domain.alldata

import lu.fisch.canze.domain.obd.FrameId

/** An ECU whose frames "All data" reads. */
data class QueryEcu(
    val mnemonic: String,
    val name: String,
    val renaultId: Int,
    /** The CAN id the ECU answers on (0x801: the free frames). */
    val fromId: Int,
    /** Response id of the diagnostic session request (e.g. "5003"). */
    val startDiag: String,
    val sessionRequired: Boolean,
)

/** A frame of the loaded definitions. */
interface EcuFrame {
    val id: FrameId

    /** A frame inside an ISO-TP answer (it has a containing frame). */
    val isSubframe: Boolean

    /** One line per field ("sid,name,value,unit" as `Field.getDebugValue`); a non-empty [error] replaces the value. */
    fun fieldLines(error: String = ""): List<String>
}

/**
 * The definitions and the dongle "All data" works with. [loadEcu] replaces the car's definitions
 * with those of one ECU, [restart] loads the car's again and starts the poller.
 */
interface AllDataSource {
    /** The ECUs to choose from (real, reachable ECUs of the current car). */
    fun ecus(): List<QueryEcu>

    /** By mnemonic or alias. */
    fun findEcu(mnemonic: String): QueryEcu?

    /** False if the ECU has no definitions (the car's are loaded again then). */
    fun loadEcu(ecu: QueryEcu): Boolean

    /** The frames of the loaded definitions, in their order. */
    fun frames(): List<EcuFrame>

    fun hasField(sid: String): Boolean

    /** The frame is in the loaded definitions (a request for any other is not sent). */
    fun hasFrame(frame: FrameId): Boolean

    /** (Re)initialises the dongle; false if that failed. */
    fun initDevice(): Boolean

    /** ZOE phase 2: ECUs behind the gateway need the diagnostic session kept alive. */
    val isPh2: Boolean

    /** Stops the poller; false if no dongle is connected. */
    suspend fun stopPoller(): Boolean

    /** Loads the car's definitions again and restarts the poller. */
    suspend fun restart()
}
