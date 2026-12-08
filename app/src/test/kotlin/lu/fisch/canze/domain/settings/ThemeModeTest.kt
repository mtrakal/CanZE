package lu.fisch.canze.domain.settings

import androidx.appcompat.app.AppCompatDelegate
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The stored keys of the theme are pinned: they are in users' settings files. */
class ThemeModeTest :
    ShouldSpec({
        should("keep the stored keys") {
            ThemeMode.entries.associate { it.name to it.key } shouldBe
                mapOf("SYSTEM" to "system", "DARK" to "dark", "LIGHT" to "light", "DYNAMIC" to "dynamic")
            ThemeMode.DEFAULT shouldBe ThemeMode.SYSTEM
        }

        should("find a mode by its key, none for an unknown or missing key") {
            ThemeMode.entries.forEach { ThemeMode.fromKey(it.key) shouldBe it }
            ThemeMode.fromKey("Dark") shouldBe null
            ThemeMode.fromKey("") shouldBe null
            ThemeMode.fromKey(null) shouldBe null
        }

        should("give the night mode of each mode, dynamic following the system") {
            ThemeMode.SYSTEM.nightMode shouldBe AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            ThemeMode.DYNAMIC.nightMode shouldBe AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            ThemeMode.DARK.nightMode shouldBe AppCompatDelegate.MODE_NIGHT_YES
            ThemeMode.LIGHT.nightMode shouldBe AppCompatDelegate.MODE_NIGHT_NO
        }

        should("offer Material You from Android 12 only") {
            ThemeMode.available(30) shouldBe listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT)
            ThemeMode.available(31) shouldBe listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.DYNAMIC)
        }

        should("use the wallpaper colours only for dynamic and from Android 12") {
            ThemeMode.DYNAMIC.usesDynamicColor(30) shouldBe false
            ThemeMode.DYNAMIC.usesDynamicColor(31) shouldBe true
            ThemeMode.entries.filter { it != ThemeMode.DYNAMIC }.forEach { it.usesDynamicColor(35) shouldBe false }
        }

        should("read the former displayTheme: a night mode or a boolean") {
            ThemeMode.fromOldDisplayTheme(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM) shouldBe ThemeMode.SYSTEM
            ThemeMode.fromOldDisplayTheme(AppCompatDelegate.MODE_NIGHT_NO) shouldBe ThemeMode.LIGHT
            ThemeMode.fromOldDisplayTheme(AppCompatDelegate.MODE_NIGHT_YES) shouldBe ThemeMode.DARK
            ThemeMode.fromOldDisplayTheme(true) shouldBe ThemeMode.DARK
            ThemeMode.fromOldDisplayTheme(false) shouldBe ThemeMode.SYSTEM
            ThemeMode.fromOldDisplayTheme(null) shouldBe ThemeMode.SYSTEM
            ThemeMode.fromOldDisplayTheme(7) shouldBe ThemeMode.SYSTEM
        }
    })
