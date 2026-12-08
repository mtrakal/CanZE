package lu.fisch.canze.classes

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.R

class AppStringsTest :
    ShouldSpec({
        should("return an empty string without a context") {
            AppStrings.singleFrom(null, R.string.format_NoSid) shouldBe ""
        }

        should("return null for a string array without a context") {
            AppStrings.listFrom(null, R.string.format_NoSid).shouldBeNull()
        }
    })
