package lu.fisch.canze.ui.main

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.domain.settings.SettingsRepository

class VersionChangeTest :
    ShouldSpec({
        fun repository(version: String): SettingsRepository = inMemorySettings().also { it.appVersion = version }

        should("do nothing when the version is the saved one") {
            val repository = repository("2.0")
            var cleared = 0

            VersionChange.check(repository, "2.0") { cleared++ }

            cleared shouldBe 0
            repository.appVersion shouldBe "2.0"
        }

        should("clear the data and save the new version after an update") {
            val repository = repository("1.0")
            var cleared = 0

            VersionChange.check(repository, "2.0") { cleared++ }

            cleared shouldBe 1
            repository.appVersion shouldBe "2.0"
        }

        should("clear the data on the first start") {
            val repository = repository("")
            var cleared = 0

            VersionChange.check(repository, "2.0") { cleared++ }

            cleared shouldBe 1
            repository.appVersion shouldBe "2.0"
        }

        should("keep the saved version when the current one cannot be read") {
            val repository = repository("1.0")
            var cleared = 0

            VersionChange.check(repository, "") { cleared++ }

            cleared shouldBe 1
            repository.appVersion shouldBe "1.0"
        }
    })
