package lu.fisch.canze.domain.research

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FakePollerControl

/** Test double: answers [load] with [result], records the calls. */
class FakeResearchDefinitions(var result: ResearchLoad, override var fieldLogMode: Boolean = false) : ResearchDefinitions {
    val calls = mutableListOf<String>()

    override fun load(): ResearchLoad {
        calls += "load"
        return result
    }

    override fun restore() {
        calls += "restore fieldLog=$fieldLogMode"
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ResearchUseCaseTest :
    ShouldSpec({
        val odometer = ResearchField("7ec.623206.24", "Odometer (km)", 0, false)
        val soc = ResearchField("7bb.6103.192", "Real SOC (%)", 2, false)
        val vin = ResearchField("7ec.62f190.24", "VIN ()", 0, true)

        class Fixture(result: ResearchLoad = ResearchLoad.Loaded(listOf(odometer, soc, vin))) {
            val obd = FakeObdRepository()
            val poller = FakePollerControl()
            val messages = RecordingUserMessages()
            val definitions = FakeResearchDefinitions(result)
            val useCase = ResearchUseCase(obd, definitions, poller, messages)
        }

        should("load the fields, switch the field log on and restart the poller") {
            runTest {
                val f = Fixture()

                f.useCase.start() shouldBe listOf(odometer, soc, vin)

                f.poller.calls shouldBe listOf("stop", "restart")
                f.definitions.fieldLogMode shouldBe true
            }
        }

        should("toast why there is no research file") {
            runTest {
                val f = Fixture(ResearchLoad.Failed("Research.onCreate: /x/_Research.csv does not exist"))

                f.useCase.start() shouldBe null

                f.messages.messages shouldBe listOf<UserMessage>(UserMessage.Text("Research.onCreate: /x/_Research.csv does not exist"))
                f.poller.calls shouldBe listOf("stop")
                f.definitions.fieldLogMode shouldBe false
            }
        }

        should("restore the car's fields and the field log setting when closing") {
            runTest {
                val f = Fixture()
                f.useCase.start()

                f.useCase.finish()

                f.definitions.calls shouldBe listOf("load", "restore fieldLog=true")
                f.definitions.fieldLogMode shouldBe false
                f.poller.calls shouldBe listOf("stop", "restart", "stop", "restart")
            }
        }

        should("show a value only after its first update") {
            runTest {
                val f = Fixture()
                f.obd.emit(mapOf(odometer.sid to Double.NaN, soc.sid to Double.NaN))
                val seen = mutableListOf<Map<String, String>>()
                val collecting = launch(UnconfinedTestDispatcher(testScheduler)) {
                    f.useCase.observe(listOf(odometer, soc, vin)).collect { seen += it }
                }

                seen.last() shouldBe emptyMap()

                f.obd.emit(mapOf(odometer.sid to Double.NaN, soc.sid to 78.5))
                f.obd.emitText(mapOf(vin.sid to "VF1"))
                val expected = String.format(Locale.getDefault(), "%.2f", 78.5)
                seen.last() shouldBe mapOf(soc.sid to expected, vin.sid to "VF1")
                collecting.cancel()
            }
        }

        should("poll every field at the frame rate") {
            val f = Fixture()
            val values = f.useCase.observe(listOf(odometer, soc, vin))

            values shouldNotBe null
            f.obd.observed shouldBe listOf(listOf(odometer.sid, soc.sid), listOf(vin.sid))
            f.obd.intervals shouldBe listOf(0, 0)
        }

        should("format numbers as ResearchActivity") {
            ResearchUseCase.numberText(Double.NaN, 2) shouldBe "Nan"
            ResearchUseCase.numberText(12.0, 0) shouldBe "12"
            ResearchUseCase.numberText(1.5, 2) shouldBe String.format(Locale.getDefault(), "%.2f", 1.5)
        }
    })
