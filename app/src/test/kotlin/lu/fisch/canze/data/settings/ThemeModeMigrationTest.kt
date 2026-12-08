package lu.fisch.canze.data.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.datastore.preferences.core.Preferences
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking

/** The former `displayTheme` number (or boolean) becomes the key of a theme, once. */
class ThemeModeMigrationTest :
    ShouldSpec({
        fun migrate(old: Map<String, Any>): Preferences = runBlocking { ThemeModeMigration().migrate(preferencesOf(old)) }

        should("keep the choice of the user") {
            migrate(mapOf("displayTheme" to AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)).setting("displayThemeMode") shouldBe "system"
            migrate(mapOf("displayTheme" to AppCompatDelegate.MODE_NIGHT_NO)).setting("displayThemeMode") shouldBe "light"
            migrate(mapOf("displayTheme" to AppCompatDelegate.MODE_NIGHT_YES)).setting("displayThemeMode") shouldBe "dark"
        }

        should("convert the boolean of very old versions") {
            migrate(mapOf("displayTheme" to true)).setting("displayThemeMode") shouldBe "dark"
            migrate(mapOf("displayTheme" to false)).setting("displayThemeMode") shouldBe "system"
        }

        should("delete the old key and leave other settings") {
            val migrated = migrate(mapOf("displayTheme" to 2, "carModel" to 3))

            migrated.setting("displayTheme") shouldBe null
            migrated.setting("carModel") shouldBe 3
        }

        should("not overwrite a theme already stored under the new key") {
            migrate(mapOf("displayTheme" to 2, "displayThemeMode" to "dynamic")).setting("displayThemeMode") shouldBe "dynamic"
        }

        should("run only while the old key is there") {
            runBlocking {
                ThemeModeMigration().shouldMigrate(preferencesOf(mapOf("displayTheme" to 1))) shouldBe true
                ThemeModeMigration().shouldMigrate(preferencesOf(mapOf("displayThemeMode" to "dark"))) shouldBe false
                ThemeModeMigration().shouldMigrate(preferencesOf(emptyMap())) shouldBe false
            }
        }
    })
