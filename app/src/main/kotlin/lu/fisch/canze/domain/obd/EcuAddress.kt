package lu.fisch.canze.domain.obd

/**
 * Where an ECU listens ([toId]) and answers ([fromId]), for requests to an ECU the car definitions
 * may not address (the R-Link on the multimedia CAN). [startDiag] is the positive answer of its
 * diagnostic session request (`50c0` for the request `10c0`).
 */
data class EcuAddress(val name: String, val toId: Int, val fromId: Int, val startDiag: String = "50c0")
