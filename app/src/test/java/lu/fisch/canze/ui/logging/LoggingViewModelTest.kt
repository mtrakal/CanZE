package lu.fisch.canze.ui.logging

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.fieldlogging.FieldLoggingRepository
import lu.fisch.canze.domain.fieldlogging.LoggableField
import lu.fisch.canze.domain.fieldlogging.LoggedField

/** `LoggingActivity` as a ViewModel; the logger is a mock. */
@OptIn(ExperimentalCoroutinesApi::class)
class LoggingViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        val speed = LoggableField("5d7.0", "5d7.0 : Speed [km/h]")
        val power = LoggableField("800.6109.24", "800.6109.24 : Power [kW]")

        fun repository(logged: MutableList<LoggedField> = mutableListOf()): FieldLoggingRepository = mockk(relaxed = true) {
            every { field("5d7.0") } returns speed
            every { field("800.6109.24") } returns power
            every { loggedFields() } answers { logged.toList() }
            every { add(any(), any()) } answers {
                val field = if (firstArg<String>() == speed.sid) speed else power
                if (logged.none { entry -> entry.field == field }) logged += LoggedField(field, secondArg())
            }
            every { remove(any()) } answers {
                val sid = firstArg<String>()
                logged.removeAll { entry -> entry.field.sid == sid }
            }
        }

        should("offer speed and power and the intervals of the old screen") {
            val state = LoggingViewModel(repository()).state.value

            state.fields shouldBe listOf(speed, power)
            state.intervals shouldBe listOf(5, 10, 15, 20, 25, 30, 60, 90, 120)
            state.logged shouldBe emptyList()
        }

        should("leave out a field the car does not have") {
            val repository = repository().also { every { it.field("800.6109.24") } returns null }

            LoggingViewModel(repository).state.value.fields shouldBe listOf(speed)
        }

        should("add the chosen field at the chosen interval and list it") {
            val repository = repository()
            val viewModel = LoggingViewModel(repository)

            viewModel.onIntent(LoggingIntent.SelectField(1))
            viewModel.onIntent(LoggingIntent.SelectInterval(6))
            viewModel.onIntent(LoggingIntent.Add)

            verify { repository.add("800.6109.24", 60) }
            viewModel.state.value.logged shouldBe listOf(LoggedField(power, 60))
        }

        should("delete only the field of the row") {
            val logged = mutableListOf(LoggedField(speed, 5), LoggedField(power, 10))
            val viewModel = LoggingViewModel(repository(logged))

            viewModel.onIntent(LoggingIntent.Delete(speed.sid))

            viewModel.state.value.logged shouldBe listOf(LoggedField(power, 10))
        }
    })
