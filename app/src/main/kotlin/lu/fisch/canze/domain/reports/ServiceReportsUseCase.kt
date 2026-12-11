package lu.fisch.canze.domain.reports

import java.util.Locale
import lu.fisch.canze.domain.obd.EcuAddress
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse

/**
 * A value in the answer to one request, as a line of the field CSV files: bits [startBit] to
 * [endBit] (counted from the first bit of the answer, highest bit first), `(raw - offset) * resolution`.
 */
data class RawField(val ecu: EcuAddress, val responseId: String, val startBit: Int, val endBit: Int, val resolution: Double = 1.0, val offset: Long = 0) {
    /** The value in [answer] (hex, starting with the response id), NaN if the answer is too short or not hex. */
    fun decode(answer: String): Double {
        val digits = answer.take(endBit / BITS_PER_HEX_DIGIT + 1).map { it.digitToIntOrNull(HEX) }
        if (digits.size * BITS_PER_HEX_DIGIT <= endBit || null in digits) return Double.NaN
        var raw = 0L
        for (bit in startBit..endBit) {
            val digit = digits[bit / BITS_PER_HEX_DIGIT] ?: 0
            val set = (digit shr (BITS_PER_HEX_DIGIT - 1 - bit % BITS_PER_HEX_DIGIT)) and 1
            raw = (raw shl 1) or set.toLong()
        }
        return (raw - offset) * resolution
    }

    private companion object {
        const val BITS_PER_HEX_DIGIT = 4
        const val HEX = 16
    }
}

/**
 * Reads the values of a service report once, ZOE phase 1 only. Every frame is requested directly
 * from its ECU and decoded here, so the report does not depend on the field definitions loaded.
 * Values the car does not answer stay NaN.
 */
class ServiceReportsUseCase(private val obd: ObdRepository) {
    suspend fun battery(): BatteryReport {
        val values = read(BATTERY + CELLS + BALANCING)
        val cells = CELLS.map { values.getValue(it) }.filter { it > MIN_CELL_V }
        val balancing = BALANCING.sumOf { Integer.bitCount(values.getValue(it).takeIf { v -> !v.isNaN() }?.toInt() ?: 0) }
        val serial = values.getValue(SERIAL)
        return BatteryReport(
            stateOfHealth = values.getValue(STATE_OF_HEALTH),
            realSoc = values.getValue(REAL_SOC),
            packVoltage = values.getValue(PACK_VOLTAGE),
            cells = cells,
            cellCount = CELLS.size,
            balancingCells = balancing,
            maxChargePower = values.getValue(MAX_CHARGE_POWER),
            averageTemperature = values.getValue(AVERAGE_TEMPERATURE),
            batteryKm = values.getValue(BATTERY_KM),
            lifetimeKwh = values.getValue(LIFETIME_KWH),
            fullCharges = values.getValue(FULL_CHARGES),
            partialCharges = values.getValue(PARTIAL_CHARGES),
            serial = if (serial.isNaN() || serial <= 0) "" else serial.toLong().toString(),
        )
    }

    suspend fun aux(): AuxReport {
        val values = read(AUX)
        return AuxReport(
            voltage = values.getValue(AUX_VOLTAGE),
            dcDcVoltage = values.getValue(DC_DC_VOLTAGE),
            dcDcCurrent = values.getValue(DC_DC_CURRENT),
            dcDcLoad = values.getValue(DC_DC_LOAD),
            voltageSetpoint = values.getValue(VOLTAGE_SETPOINT),
        )
    }

    suspend fun odometer(): OdometerReport {
        val values = read(ODOMETER)
        return OdometerReport(
            evcKm = values.getValue(EVC_KM),
            clusterKm = values.getValue(CLUSTER_KM),
            unit = values.getValue(CLUSTER_UNIT),
            batteryKm = values.getValue(BATTERY_KM),
            beforeAbsToClusterKm = values.getValue(BEFORE_ABS_TO_CLUSTER),
            beforeClusterToAbsKm = values.getValue(BEFORE_CLUSTER_TO_ABS),
        )
    }

    /** One request per frame; the cluster wants its diagnostic session first. */
    private suspend fun read(fields: List<RawField>): Map<RawField, Double> {
        val values = mutableMapOf<RawField, Double>()
        val sessions = mutableSetOf<EcuAddress>()
        for ((frame, inFrame) in fields.groupBy { it.ecu to it.responseId.lowercase(Locale.ROOT) }) {
            val (ecu, responseId) = frame
            if (ecu == TDB && sessions.add(ecu)) obd.request(ecu, ecu.startDiag)
            val answer = (obd.request(ecu, responseId) as? ObdResponse.Data)?.hex?.lowercase(Locale.ROOT)
            for (field in inFrame) {
                values[field] = if (answer != null && answer.startsWith(responseId)) field.decode(answer) else Double.NaN
            }
        }
        return values
    }

    companion object {
        val EVC: EcuAddress = EcuAddress("EVC", 0x7e4, 0x7ec)
        val LBC: EcuAddress = EcuAddress("LBC", 0x79b, 0x7bb)
        val TDB: EcuAddress = EcuAddress("TDB", 0x743, 0x763)

        /** Cells below this (V) are empty slots. */
        private const val MIN_CELL_V = 0.5
        private const val CELLS_IN_6141 = 62
        private const val CELLS_ZOE = 96
        private const val CELL_BITS = 16
        private const val CELL_V = 0.001

        // field definitions of assets/ZOE/_Fields.csv, EVC_Fields.csv and TDB_Fields.csv
        val STATE_OF_HEALTH: RawField = RawField(EVC, "623206", 24, 31)
        val PACK_VOLTAGE: RawField = RawField(EVC, "623203", 24, 39, 0.5)
        val REAL_SOC: RawField = RawField(LBC, "6103", 192, 207, 0.01)
        val MAX_CHARGE_POWER: RawField = RawField(LBC, "6101", 336, 351, 0.01)
        val AVERAGE_TEMPERATURE: RawField = RawField(LBC, "6104", 600, 607, offset = 40)
        val BATTERY_KM: RawField = RawField(LBC, "6161", 96, 119)
        val LIFETIME_KWH: RawField = RawField(LBC, "6161", 120, 151)
        val SERIAL: RawField = RawField(LBC, "6162", 16, 47)
        val FULL_CHARGES: RawField = RawField(LBC, "6166", 48, 63)
        val PARTIAL_CHARGES: RawField = RawField(LBC, "6166", 64, 79)

        /** 62 cells in frame 6141, the rest in 6142, 16 bits each. */
        val CELLS: List<RawField> = (0 until CELLS_ZOE).map { cell ->
            val (frame, index) = if (cell < CELLS_IN_6141) "6141" to cell else "6142" to cell - CELLS_IN_6141
            val start = CELL_BITS * (index + 1)
            RawField(LBC, frame, start, start + CELL_BITS - 1, CELL_V)
        }

        /** Bytes 2 to 13 of frame 6107, a bit per cell. */
        val BALANCING: List<RawField> = (2..13).map { RawField(LBC, "6107", it * Byte.SIZE_BITS, it * Byte.SIZE_BITS + Byte.SIZE_BITS - 1) }

        val AUX_VOLTAGE: RawField = RawField(EVC, "622005", 24, 39, 0.01)
        val DC_DC_VOLTAGE: RawField = RawField(EVC, "623024", 24, 31, 0.1, -40)
        val DC_DC_CURRENT: RawField = RawField(EVC, "623025", 24, 31)
        val DC_DC_LOAD: RawField = RawField(EVC, "623028", 24, 31, 0.390625)
        val VOLTAGE_SETPOINT: RawField = RawField(EVC, "623023", 24, 31, 0.05, -240)

        val EVC_KM: RawField = RawField(EVC, "622006", 24, 47)
        val CLUSTER_KM: RawField = RawField(TDB, "620206", 24, 55)
        val CLUSTER_UNIT: RawField = RawField(TDB, "620104", 24, 31)
        val BEFORE_ABS_TO_CLUSTER: RawField = RawField(TDB, "622605", 24, 47)
        val BEFORE_CLUSTER_TO_ABS: RawField = RawField(TDB, "622604", 24, 47)

        private val BATTERY = listOf(
            STATE_OF_HEALTH, PACK_VOLTAGE, REAL_SOC, MAX_CHARGE_POWER, AVERAGE_TEMPERATURE,
            BATTERY_KM, LIFETIME_KWH, SERIAL, FULL_CHARGES, PARTIAL_CHARGES,
        )
        private val AUX = listOf(AUX_VOLTAGE, DC_DC_VOLTAGE, DC_DC_CURRENT, DC_DC_LOAD, VOLTAGE_SETPOINT)
        private val ODOMETER = listOf(EVC_KM, BATTERY_KM, CLUSTER_KM, CLUSTER_UNIT, BEFORE_ABS_TO_CLUSTER, BEFORE_CLUSTER_TO_ABS)
    }
}
