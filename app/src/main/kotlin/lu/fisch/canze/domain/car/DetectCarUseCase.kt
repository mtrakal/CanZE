package lu.fisch.canze.domain.car

import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse

/** What [DetectCarUseCase] found: the `CarInfo.CAR_*` models the car can be (one, or two to pick from). */
sealed interface CarDetection {
    /** The car is one of [cars]; a single one is certain. */
    data class Found(val cars: List<Int>) : CarDetection

    /** No dongle connected. */
    data object NoConnection : CarDetection

    /** The dongle is connected, no known ECU answered (ignition off, another car). */
    data object NoAnswer : CarDetection
}

/**
 * Tells the model from the ECUs that answer, asked in this order:
 * - a ZOE phase 2 (ZE50) has 29 bit CAN ids: its battery controller (`18DAF1DB`) answers;
 * - a Dacia Spring has a DC-DC converter of its own at `776` (a ZOE phase 1 has it in the PEB);
 * - a ZOE phase 1 battery controller (`7BB`) tells its battery by the diagnostic version of its
 *   identification (`21 80`, byte 7): 53 (0x35) for the 41 kWh battery (ZE40, `EV_BMS v6.x LR` in
 *   DDT4All), lower for the 22 kWh one (ZE22). The motor (R or Q) is not told apart: both models stay.
 *
 * [connect] connects the dongle and says whether it is connected.
 */
class DetectCarUseCase(private val obd: ObdRepository, private val connect: suspend () -> Boolean) {
    suspend operator fun invoke(): CarDetection = when {
        !connect() -> CarDetection.NoConnection
        answers(PH2_LBC, IDENTIFICATION_UDS) -> CarDetection.Found(listOf(CarInfo.CAR_X10PH2.toInt()))
        answers(SPRING_DCDC, IDENTIFICATION_UDS) -> CarDetection.Found(listOf(CarInfo.CAR_SPRING.toInt()))
        else -> phase1()
    }

    private suspend fun phase1(): CarDetection {
        val lbc = obd.request(PH1_LBC, IDENTIFICATION_KWP) as? ObdResponse.Data
        val diagVersion = lbc?.hex?.chunked(2)?.getOrNull(DIAG_VERSION_BYTE)?.toIntOrNull(HEX)
        return when {
            diagVersion == null -> CarDetection.NoAnswer
            diagVersion >= ZE40_DIAG_VERSION -> CarDetection.Found(listOf(CarInfo.CAR_ZOE_R90.toInt(), CarInfo.CAR_ZOE_Q90.toInt()))
            else -> CarDetection.Found(listOf(CarInfo.CAR_ZOE_R240.toInt(), CarInfo.CAR_ZOE_Q210.toInt()))
        }
    }

    /** The ECU is there: it answered, also with a negative response (`7F`). */
    private suspend fun answers(ecu: EcuAddress, responseId: String): Boolean = when (val answer = obd.request(ecu, responseId)) {
        is ObdResponse.Data -> true
        is ObdResponse.Error -> answer.reason.contains(NEGATIVE, ignoreCase = true)
    }

    companion object {
        val PH2_LBC = EcuAddress("LBC", toId = 0x18dadbf1, fromId = 0x18daf1db, startDiag = "5003")
        val SPRING_DCDC = EcuAddress("DCDC", toId = 0x756, fromId = 0x776, startDiag = "5003")
        val PH1_LBC = EcuAddress("LBC", toId = 0x79b, fromId = 0x7bb)

        /** KWP2000 ReadEcuIdentification 80 (phase 1). */
        const val IDENTIFICATION_KWP = "6180"

        /** UDS ReadDataByIdentifier F190 (the VIN), answered by UDS ECUs. */
        const val IDENTIFICATION_UDS = "62f190"

        /** The diagnostic version in the `61 80` answer (as DDT4All reads it). */
        const val DIAG_VERSION_BYTE = 7
        const val ZE40_DIAG_VERSION = 0x35
        private const val HEX = 16

        /** How the dongle layer reports a negative response (`Message.isotp.startswith7f`). */
        private const val NEGATIVE = "7f"
    }
}
