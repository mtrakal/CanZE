package lu.fisch.canze.data.settings

import androidx.datastore.preferences.core.Preferences
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.ui.navigation.ScreenCatalog

/** Numbers in the settings (startup id, `buttonC*` positions in the screens sorted by title) become screen keys. */
class ScreenKeysMigrationTest :
    ShouldSpec({
        // titles whose order is the reverse of the catalog's title resource order
        val reversed = ScreenKeysMigration { res -> (Int.MAX_VALUE - res).toString().padStart(10, '0') }
        val byTitle = ScreenCatalog.all.sortedBy { Int.MAX_VALUE - it.title }.map { it.key }

        fun migrate(old: Map<String, Any>, migration: ScreenKeysMigration = reversed): Preferences =
            runBlocking { migration.migrate(preferencesOf(old)) }

        should("convert the startup id to the key of the screen with that id") {
            ScreenKeysMigration.OLD_IDS shouldBe ScreenCatalog.all.map { it.key }
            ScreenKeysMigration.OLD_IDS.forEachIndexed { id, key ->
                migrate(mapOf("displayStartupActivity" to id)).setting("displayStartupScreen") shouldBe key
            }
        }

        should("delete the old startup key, also when its id is unknown or not a number") {
            for (old in listOf(99, -1, "3")) {
                val migrated = migrate(mapOf("displayStartupActivity" to old))
                migrated.setting("displayStartupActivity") shouldBe null
                migrated.setting("displayStartupScreen") shouldBe null
            }
        }

        should("resolve the button positions in the screens sorted by title, in button order") {
            val migrated = migrate(mapOf("buttonC0" to 0, "buttonC1" to 5, "buttonC2" to -1, "buttonC3" to 23, "buttonC4" to 2))

            migrated.setting("customTabScreens") shouldBe listOf(byTitle[0], byTitle[5], byTitle[23], byTitle[2]).joinToString(",")
        }

        should("sort by the label: equal titles keep the id order") {
            val sameTitles = ScreenKeysMigration { "A" }

            migrate(mapOf("buttonC0" to 0, "buttonC1" to 1), sameTitles).setting("customTabScreens") shouldBe "consumption,charging"
        }

        should("ignore positions out of range or of another type, and delete all old keys") {
            val old = mapOf("buttonC0" to 24, "buttonC1" to "x", "buttonC2" to -2, "buttonC3" to 1, "buttonC13" to 0, "displayStartupActivity" to 2)
            val migrated = migrate(old)

            migrated.setting("customTabScreens") shouldBe listOf(byTitle[1], byTitle[0]).joinToString(",")
            (0..13).forEach { migrated.setting("buttonC$it") shouldBe null }
            migrated.setting("displayStartupActivity") shouldBe null
        }

        should("store nothing when no button is set, and run only while an old key exists") {
            runBlocking {
                reversed.shouldMigrate(preferencesOf(mapOf("buttonC0" to -1))) shouldBe true
                reversed.migrate(preferencesOf(mapOf("buttonC0" to -1))).setting("customTabScreens") shouldBe null
                reversed.shouldMigrate(preferencesOf(mapOf("customTabScreens" to "tires", "loss" to 3))) shouldBe false
                reversed.shouldMigrate(preferencesOf(emptyMap())) shouldBe false
            }
        }

        should("keep the new storage when it is already there") {
            val migrated = migrate(
                mapOf("buttonC0" to 0, "customTabScreens" to "tires", "displayStartupActivity" to 1, "displayStartupScreen" to "range"),
            )

            migrated.setting("customTabScreens") shouldBe "tires"
            migrated.setting("displayStartupScreen") shouldBe "range"
            migrated.setting("buttonC0") shouldBe null
        }

        should("convert the position of the startup tab to its key") {
            ScreenKeysMigration.OLD_MENUS shouldBe listOf(HomeTab.MAIN, HomeTab.TECHNICAL, HomeTab.EXPERIMENTAL, HomeTab.CUSTOM)
            listOf("main", "technical", "experimental", "custom").forEachIndexed { position, key ->
                val migrated = migrate(mapOf("displayStartupMenu" to position))

                migrated.setting("displayStartupTab") shouldBe key
                migrated.setting("displayStartupMenu") shouldBe null
            }
        }

        should("drop an unknown position of the startup tab") {
            for (old in listOf(4, -1, 99, "1")) {
                val migrated = migrate(mapOf("displayStartupMenu" to old))

                migrated.setting("displayStartupTab") shouldBe null
                migrated.setting("displayStartupMenu") shouldBe null
            }
        }

        should("convert the old m<n> value of the startup screen to the tab, and drop an unknown one") {
            val migrated = migrate(mapOf("displayStartupScreen" to "m2"))

            migrated.setting("displayStartupTab") shouldBe "experimental"
            migrated.setting("displayStartupScreen") shouldBe null
            runBlocking { reversed.shouldMigrate(preferencesOf(mapOf("displayStartupScreen" to "m1"))) } shouldBe true
            migrate(mapOf("displayStartupScreen" to "m9")).setting("displayStartupTab") shouldBe null
            migrate(mapOf("displayStartupScreen" to "m9")).setting("displayStartupScreen") shouldBe null
        }

        should("keep a screen key and the new tab key as they are") {
            runBlocking { reversed.shouldMigrate(preferencesOf(mapOf("displayStartupScreen" to "tires", "displayStartupTab" to "main"))) } shouldBe false
            val migrated = migrate(mapOf("displayStartupMenu" to 2, "displayStartupTab" to "custom", "displayStartupScreen" to "tires"))

            migrated.setting("displayStartupTab") shouldBe "custom"
            migrated.setting("displayStartupScreen") shouldBe "tires"
            migrated.setting("displayStartupMenu") shouldBe null
        }

        should("keep both the tab and the screen of an old startup screen") {
            val migrated = migrate(mapOf("displayStartupMenu" to 1, "displayStartupActivity" to 7))

            migrated.setting("displayStartupTab") shouldBe "technical"
            migrated.setting("displayStartupScreen") shouldBe "charging_tech"
        }
    })
