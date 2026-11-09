package lu.fisch.canze.domain.settings

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The stored keys of the UI style are pinned: they are in users' settings files. */
class UiStyleTest :
    ShouldSpec({
        should("keep the stored keys") {
            UiStyle.entries.associate { it.name to it.key } shouldBe
                mapOf("CLASSIC" to "classic", "MODERN" to "modern")
            UiStyle.DEFAULT shouldBe UiStyle.MODERN
        }

        should("find a style by its key, none for an unknown or missing key") {
            UiStyle.fromKey("classic") shouldBe UiStyle.CLASSIC
            UiStyle.fromKey("modern") shouldBe UiStyle.MODERN
            UiStyle.fromKey("nonsense") shouldBe null
            UiStyle.fromKey("Classic") shouldBe null
            UiStyle.fromKey("") shouldBe null
            UiStyle.fromKey(null) shouldBe null
        }

        should("have distinct lower-case keys") {
            UiStyle.entries.map { it.key }.toSet().size shouldBe UiStyle.entries.size
            UiStyle.entries.forEach { it.key shouldBe it.key.lowercase() }
        }
    })
