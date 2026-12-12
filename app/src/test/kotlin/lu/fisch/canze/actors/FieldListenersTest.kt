package lu.fisch.canze.actors

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.interfaces.FieldListener

/** Screens remove their listeners while the poller notifies them (a crash on 11-12 in the field). */
class FieldListenersTest :
    ShouldSpec({
        fun field() = Field("7ec.622002.24", Frame(0x7ec, 0, null, "622002", null), 24, 31, 1.0, 0, 0, "%", "622002", 0, "soc", "")

        should("notify the remaining listeners when one removes itself while being notified") {
            val soc = field()
            val seen = mutableListOf<String>()
            var armed = false
            val leaving = object : FieldListener {
                // addListener notifies at once; listeners get a clone: remove from the real field
                override fun onFieldUpdateEvent(field: Field) {
                    seen += "leaving"
                    if (armed) soc.removeListener(this)
                }
            }
            val staying = FieldListener { seen += "staying" }
            soc.addListener(leaving)
            soc.addListener(staying)
            seen.clear()
            armed = true

            soc.setValue(42.0)

            seen shouldBe listOf("leaving", "staying")
            soc.fieldListeners.size shouldBe 1
        }

        should("add a listener only once") {
            val field = field()
            val listener = FieldListener { }
            field.addListener(listener)
            field.addListener(listener)
            field.fieldListeners.size shouldBe 1
        }
    })
