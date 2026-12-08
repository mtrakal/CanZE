package lu.fisch.canze.ui.consumption

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.classes.ColorRanges
import lu.fisch.canze.ui.theme.WidgetPalette
import lu.fisch.canze.widgets.WidgetColor
import lu.fisch.canze.widgets.toWidgetHex

class ConsumptionColorRangesTest :
    ShouldSpec({
        // the spec's colorRanges JSON, parsed as WidgetFactory does (single quotes replaced)
        val ranges = ColorRanges("[${deltaColorRanges()}]".replace("'", "\""))

        should("decode the delta ranges to the former transGreen and transRed") {
            ranges.getColor(RANGE_DELTA, -5.0, Color.Unspecified) shouldBe Color(0xFF30FF30)
            ranges.getColor(RANGE_DELTA, 5.0, Color.Unspecified) shouldBe Color(0xFFFF3030)
        }

        should("write the palette colours as hex text that decodes back to them") {
            WidgetPalette.deltaGreen.toWidgetHex() shouldBe "#ff30ff30"
            WidgetPalette.deltaRed.toWidgetHex() shouldBe "#ffff3030"
            WidgetColor.decode(WidgetPalette.deltaGreen.toWidgetHex()) shouldBe WidgetPalette.deltaGreen
        }

        should("no longer resolve colour resource or theme attribute names: they decode to INVALID") {
            WidgetColor.decode("@color/transGreen") shouldBe WidgetColor.INVALID
            WidgetColor.decode("?android:attr/colorForeground") shouldBe WidgetColor.INVALID
        }
    })
