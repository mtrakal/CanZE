package lu.fisch.canze.data.settings

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.NoOpLogger
import lu.fisch.canze.domain.messages.MessageLevel

/** `SettingsActivity.convertOldSettings` as a DataStore migration. */
class OldSettingsMigrationTest :
    ShouldSpec({
        val migration = OldSettingsMigration(NoOpLogger)

        should("move the keys of old versions to today's keys and mark them moved") {
            val old = preferencesOf(mapOf("device" to "ELM327", "car" to "ZOE ZE50", "optSafe" to "false", "startMenu" to 2, "loss" to 15))

            migration.shouldMigrate(old) shouldBe true
            val settings = inMemorySettings(dataStore = InMemoryDataStore(migration.migrate(old)))

            val stored = settings.load()
            stored.deviceType shouldBe "ELM327"
            stored.car shouldBe CarInfo.CAR_X10PH2.toInt()
            stored.safeDrivingMode shouldBe false
            val migrated = migration.migrate(old)
            // still the old number: ScreenKeysMigration makes the tab key of it
            migrated.setting("displayStartupMenu") shouldBe 2
            migrated.setting("device") shouldBe null
            migrated.setting("car") shouldBe null
            // not an old key: kept
            migrated.setting("loss") shouldBe 15
            migrated.setting("appOldSettingsMigrated") shouldBe true
        }

        should("run only once") {
            val done = preferencesOf(mapOf("appOldSettingsMigrated" to true, "car" to "ZOE ZE50"))

            migration.shouldMigrate(done) shouldBe false
        }

        should("use the defaults for values that are no numbers") {
            val migrated = migration.migrate(preferencesOf(mapOf("optToast" to "x", "optDark" to "x", "car" to "Fluence")))

            migrated.setting("displayToastLevel") shouldBe MessageLevel.DEFAULT.value
            migrated.setting("displayTheme") shouldBe -1
            migrated.setting("carModel") shouldBe CarInfo.CAR_NONE.toInt()
        }
    })
