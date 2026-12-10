package lu.fisch.canze.ui.onboarding

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.ui.settings.SettingsViewModel

/** The first start: terms, car, permissions, connection. */
class OnboardingViewModelTest :
    ShouldSpec({
        class Setup(stored: Map<String, Any> = emptyMap(), var allowed: Boolean = false) {
            val settings = inMemorySettings(stored)
            val viewModel = OnboardingViewModel(settings) { allowed }
            val state get() = viewModel.state.value
        }

        val zoe = CarInfo.CAR_X10PH2.toInt()

        context("when it shows") {
            should("show on the first start, and while no car is chosen") {
                OnboardingViewModel.needed(inMemorySettings()) shouldBe true
                OnboardingViewModel.needed(inMemorySettings(mapOf("appDisclaimerSeen" to true))) shouldBe true
                OnboardingViewModel.needed(inMemorySettings(mapOf("appDisclaimerSeen" to true, "carModel" to zoe))) shouldBe false
            }

            should("start with the terms, or with the car when they were accepted before") {
                Setup().state.step shouldBe OnboardingStep.TERMS
                Setup(mapOf("appDisclaimerSeen" to true)).state.step shouldBe OnboardingStep.CAR
            }
        }

        context("the steps") {
            should("store the accepted terms and ask for the car") {
                val setup = Setup()

                setup.viewModel.onIntent(OnboardingIntent.Accept)

                setup.settings.disclaimerSeen shouldBe true
                setup.state.step shouldBe OnboardingStep.CAR
            }

            should("close the app when the terms are declined") {
                val setup = Setup()

                setup.viewModel.onIntent(OnboardingIntent.Decline)

                setup.viewModel.effects.first() shouldBe OnboardingEffect.CloseApp
                setup.settings.disclaimerSeen shouldBe false
            }

            should("go on from the car only with a car picked, and store it at once") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true))
                setup.viewModel.onIntent(OnboardingIntent.Next)
                setup.state.step shouldBe OnboardingStep.CAR

                setup.viewModel.onIntent(OnboardingIntent.PickCar(zoe))
                setup.settings[SettingKeys.carModel] shouldBe zoe
                setup.viewModel.onIntent(OnboardingIntent.Next)

                setup.state.step shouldBe OnboardingStep.PERMISSIONS
            }

            should("ask Android for the permissions, and go on whatever the answer") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true, "carModel" to zoe))
                setup.viewModel.onIntent(OnboardingIntent.Next)

                setup.viewModel.onIntent(OnboardingIntent.Next)
                setup.viewModel.effects.first() shouldBe OnboardingEffect.RequestBluetooth

                setup.viewModel.onIntent(OnboardingIntent.PermissionsResult(granted = false))
                setup.state.step shouldBe OnboardingStep.CONNECTION
            }

            should("not ask for permissions already granted, and skip them on request") {
                val granted = Setup(mapOf("appDisclaimerSeen" to true, "carModel" to zoe), allowed = true)
                granted.viewModel.onIntent(OnboardingIntent.Next)
                granted.state.bluetoothAllowed shouldBe true
                granted.viewModel.onIntent(OnboardingIntent.Next)
                granted.state.step shouldBe OnboardingStep.CONNECTION

                val skipped = Setup(mapOf("appDisclaimerSeen" to true, "carModel" to zoe))
                skipped.viewModel.onIntent(OnboardingIntent.Next)
                skipped.viewModel.onIntent(OnboardingIntent.Skip)
                skipped.state.step shouldBe OnboardingStep.CONNECTION
            }

            should("go back step by step, not past the terms") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true, "carModel" to zoe))
                setup.viewModel.onIntent(OnboardingIntent.Next)
                setup.viewModel.onIntent(OnboardingIntent.Skip)

                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.state.step shouldBe OnboardingStep.PERMISSIONS
                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.state.step shouldBe OnboardingStep.CAR
                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.state.step shouldBe OnboardingStep.TERMS
            }

            should("show the home screen when the connection step is done") {
                val setup = Setup()

                setup.viewModel.onIntent(OnboardingIntent.Finish)

                setup.viewModel.effects.first() shouldBe OnboardingEffect.Done
            }
        }

        context("the connection list") {
            should("list the found dongles first, then the other ways, without the HTTP gateway") {
                val options = ConnectionOptions.of(
                    listOf(
                        SettingChoice("KONNWEI\n00:11:22:33:44:55", "00:11:22:33:44:55"),
                        SettingChoice("HTTP Gateway\n-", "Http"),
                        SettingChoice("WiFi ELM327\n192.168.0.10:35000", SettingsViewModel.VALUE_WIFI),
                        SettingChoice("Vgate (BLE)\nAA:BB", "BLE:AA:BB"),
                        SettingChoice("+ Scan for BLE dongles…\n", SettingsViewModel.VALUE_SCAN_BLE),
                        SettingChoice("+ Pair new Bluetooth device…\n", SettingsViewModel.VALUE_PAIR_NEW),
                        SettingChoice("USB: 0x0403/0x6001 (Port 0)\nFtdiSerialDriver", "USB:1002:0"),
                    ),
                )

                options.found shouldBe listOf(
                    ConnectionOption(ConnectionOption.Kind.BLUETOOTH, "00:11:22:33:44:55", "KONNWEI", "00:11:22:33:44:55"),
                    ConnectionOption(ConnectionOption.Kind.BLE, "BLE:AA:BB", "Vgate", "AA:BB"),
                )
                options.other.map { it.kind } shouldBe listOf(
                    ConnectionOption.Kind.WIFI,
                    ConnectionOption.Kind.SEARCH_BLE,
                    ConnectionOption.Kind.USB,
                )
                options.pairNew?.value shouldBe SettingsViewModel.VALUE_PAIR_NEW
            }
        }
    })
