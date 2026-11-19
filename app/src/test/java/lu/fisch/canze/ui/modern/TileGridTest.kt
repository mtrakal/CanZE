package lu.fisch.canze.ui.modern

import androidx.compose.ui.unit.dp
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class TileGridTest :
    ShouldSpec({
        // the window width less the screen padding (2 × 16 dp)
        should("put two tiles in a row on a phone") {
            tileColumns(379.dp, MIN_TILE, 4) shouldBe 2
        }

        should("put three in a row from the medium width and four on a foldable or tablet") {
            tileColumns(568.dp, MIN_TILE, 4) shouldBe 3
            tileColumns(641.dp, MIN_TILE, 4) shouldBe 4
            tileColumns(1248.dp, MIN_TILE, 4) shouldBe 4
        }

        should("keep at least one column and never more than the maximum") {
            tileColumns(0.dp, MIN_TILE, 4) shouldBe 1
            tileColumns(100.dp, MIN_TILE, 4) shouldBe 1
            tileColumns(1248.dp, MIN_TILE, 2) shouldBe 2
        }

        should("count the gaps between the tiles") {
            // two tiles of 140 dp need 288 dp with the 8 dp gap
            tileColumns(287.dp, MIN_TILE, 4) shouldBe 1
            tileColumns(288.dp, MIN_TILE, 4) shouldBe 2
        }
    })
