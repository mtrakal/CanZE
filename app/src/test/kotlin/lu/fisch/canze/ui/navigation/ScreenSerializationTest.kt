package lu.fisch.canze.ui.navigation

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/**
 * The back stack is saved when the app goes to the background: Navigation 3 looks up the serializer of
 * each key by its class, so a key without `@Serializable` crashes the app in `onSaveInstanceState`.
 */
class ScreenSerializationTest :
    ShouldSpec({
        should("serialize every screen key by its class, as the saved back stack does") {
            Screens.all.forEach { screen ->
                val serializer = serializer(screen.javaClass)
                Json.decodeFromString(serializer, Json.encodeToString(serializer, screen)) shouldBe screen
            }
        }

        should("serialize every screen key through the sealed interface") {
            Screens.all.forEach { screen ->
                Json.decodeFromString(Screen.serializer(), Json.encodeToString(Screen.serializer(), screen)) shouldBe screen
            }
        }
    })
