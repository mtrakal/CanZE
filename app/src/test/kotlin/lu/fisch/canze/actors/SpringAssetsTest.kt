package lu.fisch.canze.actors

import java.io.File
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.CarInfo
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/**
 * Loads the Dacia Spring definitions (assets/Spring) through the real CSV loaders and checks
 * that every field the Spring screens, Android Auto and safe driving mode ask for exists.
 */
class SpringAssetsTest {
    @Test
    fun springIsItsOwnModel() {
        assertTrue(CarInfo.isSpring)
        assertEquals("Spring/", CarInfo.assetPrefix)
    }

    @Test
    fun everyEcuHasItsDiagnosticFiles() {
        val missing = Ecus.instance.allEcus
            .map { it.mnemonic }
            .filterNot { it == "VFC" || it == "FFC" } // CanZE internals
            .flatMap { mnemonic -> listOf("_Fields.csv", "_Dtcs.csv", "_Tests.csv").map { mnemonic + it } }
            .filterNot { File(SPRING, it).isFile }
        assertTrue("missing $missing", missing.isEmpty())
        assertTrue(Ecus.instance.allEcus.size >= MIN_ECUS)
    }

    @Test
    fun fieldsUsedBySpringScreensExist() {
        val sids = listOf(
            // safe driving mode, Android Auto, summary
            Sid.RealSpeed, Sid.UserSoC, Sid.RealSoC, Sid.HVSoC, Sid.AvailableEnergy,
            Sid.RangeEstimate, Sid.SOHAvg, Sid.SOH, Sid.HvTemp, Sid.RealOdometer, Sid.ExternalTemp,
            // battery, heatmap, charging history, ELM test
            Sid.BatterySerial, Sid.Preamble_CellVoltages1 + 16, Sid.Preamble_CellVoltages2 + 160,
            Sid.Total_Spring_Regen_kWh, "7ec.6180.144",
            // climate
            Sid.ClimBlowerSpeed, Sid.ClimACConsumption, Sid.ClimACCompressorState,
            Sid.ClimACCompressorAuth, Sid.ClimACCompressorRPM, Sid.ClimACCompressorVoltage,
            Sid.ClimACCompressorTemp, Sid.ClimACCompressorError, Sid.ClimACCompressorInterlock,
            Sid.FreonPressure, Sid.BCBWaterTemp, Sid.BCBInternalTemp, Sid.HeatWaterTemp,
            Sid.FanCabinStatus, Sid.ETSState, Sid.FanActivation, Sid.EngineFanSpeedCounter,
            // virtual fields with Spring specific sources
            "800.6101.24", "800.610a.24", "800.610b.24", "800.610c.24", "800.6103.24",
            "800.6105.24", "800.6109.24", "800.610d.24",
        )
        val missing = sids.filter { Fields.instance.getBySID(it) == null }
        assertTrue("missing $missing", missing.isEmpty())
    }

    @Test
    fun speedIsReadFromTheEvcByIsoTp() {
        val speed = Fields.instance.getBySID(Sid.RealSpeed)
        assertNotNull(speed)
        speed!!
        assertTrue(speed.isIsoTp)
        assertEquals(0x7ec, speed.frame.fromId)

        // 0x0fa0 = 4000 * 0.01 km/h
        Message(speed.frame, "6220030fa0", false).onMessageCompleteEvent()

        assertEquals(40.0, speed.getValue(), DELTA)
    }

    @Test
    fun statusFieldsCarryTheirValueList() {
        val state = Fields.instance.getBySID(Sid.ClimACCompressorState)
        assertNotNull(state)
        state!!
        assertTrue(state.isList())

        // bits 30..31 (bit 0 = MSB of the first byte) are the two lowest bits of byte 4: 0b11 = on
        Message(state.frame, "62343b03", false).onMessageCompleteEvent()

        assertEquals("3:Compressor On", state.listValue)
    }

    @Test
    fun cellVoltagesUseOneRequestPerCell() {
        // the Spring LBC answers one cell per request (229021 = cell 1 ... 22906a = cell 72),
        // but keeps the ZOE SIDs, so the heatmap and the battery graph work unchanged
        val cell = Fields.instance.getBySID(Sid.Preamble_CellVoltages1 + 16)
        assertNotNull(cell)
        cell!!
        assertEquals("629021", cell.responseId?.lowercase())
        assertNotNull(Fields.instance.getBySID(Sid.Preamble_CellVoltages2 + 160)) // cell 72
        assertNull(Fields.instance.getBySID(Sid.Preamble_CellVoltages2 + 176)) // no cell 73

        // 0x0d05 = 3333 * 0.000976563 V
        Message(cell.frame, "6290210d05", false).onMessageCompleteEvent()

        assertEquals(3.255, cell.getValue(), CELL_DELTA)
    }

    companion object {
        private val SPRING = File("src/main/assets/Spring")
        private const val DELTA = 1e-9
        private const val CELL_DELTA = 1e-3
        private const val MIN_ECUS = 15
        private var previousCar = 0

        @BeforeClass
        @JvmStatic
        fun loadSpring() {
            val appState = CanZeApplication.container.appState
            previousCar = appState.car
            appState.car = CarInfo.CAR_SPRING.toInt()
            resetSingletons()
            // the constructors try to load the default assets, which fails quietly without a context
            val ecus = Ecus.instance
            val frames = Frames.instance
            val fields = Fields.instance
            ecus.allEcus.clear()
            frames.allFrames.clear()
            fields.allFields.clear()

            lines("_Ecus.csv").forEach { ecus.fillOneLine(it) }
            lines("_Frames.csv").forEach { frames.fillOneLine(it) }
            lines("_Fields.csv").forEach { fields.fillOneLine(it) }
            // the virtual fields the Spring changes (the range ones need the database, so not all)
            listOf("6100", "6101", "610a", "610b", "610c", "6103", "6105", "6109", "610d").forEach { fields.addVirtualField(it) }
        }

        @AfterClass
        @JvmStatic
        fun restore() {
            resetSingletons()
            CanZeApplication.container.appState.car = previousCar
        }

        private fun resetSingletons() {
            for (c in listOf(Ecus::class.java, Frames::class.java, Fields::class.java)) {
                val instance = c.getDeclaredField("holder")
                instance.isAccessible = true
                instance.set(null, null)
            }
        }

        private fun lines(name: String): List<String> = File(SPRING, name).readLines(Charsets.UTF_8)
    }
}
