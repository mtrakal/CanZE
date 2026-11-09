package lu.fisch.canze.androidauto

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.ui.navigation.ScreenCatalog

/** The Android Auto custom tab shows the fields of exactly the screens chosen by key. */
class ActivityFieldMapperTest :
    ShouldSpec({
        should("aggregate the SIDs of exactly the selected screens, unique, in order") {
            val sids = ActivityFieldMapper.getAggregatedSids(listOf(ScreenCatalog.BRAKING, ScreenCatalog.AVERAGE_SPEED, ScreenCatalog.TIRES))

            sids?.toList() shouldBe listOf(
                Sid.TotalPotentialResistiveWheelsTorque,
                Sid.FrictionTorque,
                Sid.ElecBrakeTorque,
                Sid.RealSpeed,
                Sid.TripMeterB,
                Sid.TireFLPressure,
                Sid.TireFRPressure,
                Sid.TireRLPressure,
                Sid.TireRRPressure,
                Sid.TireFLState,
                Sid.TireFRState,
                Sid.TireRLState,
                Sid.TireRRState,
            )
        }

        should("ignore unknown keys and use the default fields for none") {
            ActivityFieldMapper.getAggregatedSids(listOf("bogus"))?.toList() shouldBe null
            ActivityFieldMapper.getAggregatedSids(emptyList())?.toList() shouldBe null
            ActivityFieldMapper.getAggregatedSids(null)?.toList() shouldBe null
            ActivityFieldMapper.getAggregatedSids(listOf("bogus", "range"))?.first() shouldBe Sid.RangeEstimate
        }

        should("have fields for every screen of the catalog") {
            ScreenCatalog.all.forEach {
                (ActivityFieldMapper.getAggregatedSids(listOf(it.key))?.isNotEmpty() ?: false) shouldBe true
            }
        }
    })
