package lu.fisch.canze.ui.ddt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.ddt.DdtData
import lu.fisch.canze.domain.ddt.DdtValue

class DdtInputsTest :
    ShouldSpec({
        should("format values") {
            ddtText(DdtValue.Number(15_000.0, "km")) shouldBe "15000 km"
            ddtText(DdtValue.Number(12.50)) shouldBe "12.5"
            ddtText(DdtValue.Listed(1, "On")) shouldBe "On (1)"
            ddtText(DdtValue.Raw(255, "FF")) shouldBe "0xFF"
        }

        should("read back what the editor shows") {
            val km = DdtData("km", bits = 16, scaled = true, unit = "km")
            val unit = DdtData("Unit", list = mapOf(0L to "Km", 16L to "Miles"))
            val raw = DdtData("Raw")
            val vin = DdtData("VIN", bytes = 3, ascii = true)

            inputValue(km, inputText(DdtValue.Number(15_000.0, "km"))) shouldBe DdtValue.Number(15_000.0, "km")
            inputValue(km, "12,5") shouldBe DdtValue.Number(12.5, "km")
            inputValue(unit, inputText(DdtValue.Listed(16, "Miles"))) shouldBe DdtValue.Listed(16, "Miles")
            inputValue(raw, inputText(DdtValue.Raw(255, "FF"))) shouldBe DdtValue.Raw(255, "FF")
            inputValue(vin, "ABC") shouldBe DdtValue.Text("ABC")
        }

        should("refuse what is no value") {
            inputValue(DdtData("km", scaled = true), "x").shouldBeNull()
            inputValue(DdtData("Unit", list = mapOf(0L to "Km")), "5").shouldBeNull()
            inputValue(DdtData("Raw"), "zz").shouldBeNull()
            inputValue(DdtData("VIN", bytes = 2, ascii = true), "ABC").shouldBeNull()
        }
    })
