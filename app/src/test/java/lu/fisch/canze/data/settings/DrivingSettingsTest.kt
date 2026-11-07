package lu.fisch.canze.data.settings

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.driving.TripStart

/** The values of the driving screen in [SharedPreferencesSettingsRepository], as `DrivingActivity` stored them. */
class DrivingSettingsTest :
    ShouldSpec({
        should("default to nothing set and keep what is stored") {
            val repository = SharedPreferencesSettingsRepository(InMemorySharedPreferences())

            repository.destinationOdometer shouldBe 0f
            repository.tripStart shouldBe TripStart(0f, 0f, 0f)

            repository.destinationOdometer = 1234.5f
            repository.tripStart = TripStart(900f, 12f, 3f)

            repository.destinationOdometer shouldBe 1234.5f
            repository.tripStart shouldBe TripStart(900f, 12f, 3f)
        }

        should("read the old types as DrivingActivity") {
            // an old version stored the destination as an integer
            val prefs = InMemorySharedPreferences(mapOf("destOdo" to 500, "savedTripStart" to 900f, "startBdistance" to 12))
            val repository = SharedPreferencesSettingsRepository(prefs)

            repository.destinationOdometer shouldBe 500f
            // a wrong type stops reading: the rest keeps DrivingActivity's initial values
            repository.tripStart shouldBe TripStart(900f, -1f, -1f)
        }
    })
