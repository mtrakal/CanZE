package lu.fisch.canze.data.obd

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.logging.RecordingLogger
import lu.fisch.canze.domain.obd.FieldReading

private const val TOLERANCE = 1e-9

class DeviceObdRepositoryReadingsTest :
    ShouldSpec({
        val frame = Frame(0x7ec, 0, null, "62343b", null)
        val state = Field("7ec.62343b.30", frame, 30, 31, 1.0, 0, 0, "", "62343b", 0, "state", "0:Off;1:Enable;2:Fault")
        val voltage = Field("7ec.623437.24", frame, 24, 39, 0.1, 1, 0, "V", "623437", 0, "voltage", "")
        val fields = listOf(state, voltage).associateBy { it.sID }
        val repository = DeviceObdRepository({ null }, { fields[it] }, RecordingLogger(), { null }, TestDispatcherProvider(UnconfinedTestDispatcher()))

        should("give the decimals and the list entry of the value") {
            state.setValue(1.0)
            voltage.setValue(3412.0)

            val readings = repository.observeReadings(listOf(state.sID, voltage.sID)).first()

            readings[state.sID] shouldBe FieldReading(1.0, 0, "1:Enable")
            val reading = readings.getValue(voltage.sID)
            reading.value shouldBe (341.2 plusOrMinus TOLERANCE)
            reading.decimals shouldBe 1
            reading.listEntry shouldBe null
        }
    })
