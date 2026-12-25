package lu.fisch.canze.ui.onboarding

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.domain.car.CarDetection
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.elmtest.DongleCheck
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.ui.settings.SettingsViewModel

/** The first start: terms, permissions, connection, car, dongle test. */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest :
    ShouldSpec({
        class Setup(
            stored: Map<String, Any> = emptyMap(),
            var allowed: Boolean = false,
            detection: CarDetection = CarDetection.NoConnection,
            check: DongleCheck = DongleCheck.NoConnection,
        ) {
            val settings = inMemorySettings(stored)
            val viewModel = OnboardingViewModel(settings, { allowed }, { detection }, { check })
            val state get() = viewModel.state.value
        }

        val zoe = CarInfo.CAR_X10PH2.toInt()

        context("when it shows") {
            should("show on the first start, and while no car is chosen") {
                OnboardingViewModel.needed(inMemorySettings()) shouldBe true
                OnboardingViewModel.needed(inMemorySettings(mapOf("appDisclaimerSeen" to true))) shouldBe true
                OnboardingViewModel.needed(inMemorySettings(mapOf("appDisclaimerSeen" to true, "carModel" to zoe))) shouldBe false
            }

            should("start with the terms, or with the permissions when they were accepted before") {
                Setup().state.step shouldBe OnboardingStep.TERMS
                Setup(mapOf("appDisclaimerSeen" to true)).state.step shouldBe OnboardingStep.PERMISSIONS
            }
        }

        context("the steps") {
            should("store the accepted terms and ask for the permissions") {
                val setup = Setup()

                setup.viewModel.onIntent(OnboardingIntent.Accept)

                setup.settings.disclaimerSeen shouldBe true
                setup.state.step shouldBe OnboardingStep.PERMISSIONS
            }

            should("close the app when the terms are declined") {
                val setup = Setup()

                setup.viewModel.onIntent(OnboardingIntent.Decline)

                setup.viewModel.effects.first() shouldBe OnboardingEffect.CloseApp
                setup.settings.disclaimerSeen shouldBe false
            }

            should("ask Android for the permissions, and go on whatever the answer") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true))

                setup.viewModel.onIntent(OnboardingIntent.Next)
                setup.viewModel.effects.first() shouldBe OnboardingEffect.RequestBluetooth

                setup.viewModel.onIntent(OnboardingIntent.PermissionsResult(granted = false))
                setup.state.step shouldBe OnboardingStep.CONNECTION
            }

            should("not ask for permissions already granted, and skip them on request") {
                val granted = Setup(mapOf("appDisclaimerSeen" to true), allowed = true)
                granted.state.bluetoothAllowed shouldBe false
                granted.viewModel.onIntent(OnboardingIntent.Next)
                granted.state.step shouldBe OnboardingStep.CONNECTION
                granted.state.bluetoothAllowed shouldBe true

                val skipped = Setup(mapOf("appDisclaimerSeen" to true))
                skipped.viewModel.onIntent(OnboardingIntent.Skip)
                skipped.state.step shouldBe OnboardingStep.CONNECTION
            }

            should("ask for the car after the connection, with or without a dongle") {
                val saved = Setup(mapOf("appDisclaimerSeen" to true))
                saved.viewModel.onIntent(OnboardingIntent.Skip)
                saved.viewModel.onIntent(OnboardingIntent.ConnectionDone(dongle = true))
                saved.state.step shouldBe OnboardingStep.CAR
                saved.state.dongle shouldBe true

                val later = Setup(mapOf("appDisclaimerSeen" to true))
                later.viewModel.onIntent(OnboardingIntent.ConnectionDone(dongle = false))
                later.state.dongle shouldBe false
            }

            should("finish only with a car picked, and store it at once") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true))
                setup.viewModel.onIntent(OnboardingIntent.ConnectionDone(dongle = false))
                setup.viewModel.onIntent(OnboardingIntent.Next)
                setup.state.step shouldBe OnboardingStep.CAR

                setup.viewModel.onIntent(OnboardingIntent.PickCar(zoe))
                setup.settings[SettingKeys.carModel] shouldBe zoe
                setup.viewModel.onIntent(OnboardingIntent.Next)

                setup.viewModel.effects.first() shouldBe OnboardingEffect.Done
            }

            should("go back step by step, not past the terms") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true))
                setup.viewModel.onIntent(OnboardingIntent.Skip)
                setup.viewModel.onIntent(OnboardingIntent.ConnectionDone(dongle = false))

                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.state.step shouldBe OnboardingStep.CONNECTION
                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.state.step shouldBe OnboardingStep.PERMISSIONS
                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.viewModel.onIntent(OnboardingIntent.Back)
                setup.state.step shouldBe OnboardingStep.TERMS
            }
        }

        context("the car detection") {
            beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
            afterTest { Dispatchers.resetMain() }

            should("pick the car when only one model fits") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true), detection = CarDetection.Found(listOf(zoe)))

                setup.viewModel.onIntent(OnboardingIntent.Detect)

                setup.state.detection shouldBe Detection.Found(listOf(zoe))
                setup.state.car shouldBe zoe
                setup.settings[SettingKeys.carModel] shouldBe zoe
            }

            should("leave the pick to the user when two models fit") {
                val ze40 = listOf(CarInfo.CAR_ZOE_R90.toInt(), CarInfo.CAR_ZOE_Q90.toInt())
                val setup = Setup(mapOf("appDisclaimerSeen" to true), detection = CarDetection.Found(ze40))

                setup.viewModel.onIntent(OnboardingIntent.Detect)

                setup.state.detection shouldBe Detection.Found(ze40)
                setup.state.car shouldBe null
            }

            should("say when the car did not answer") {
                val setup = Setup(mapOf("appDisclaimerSeen" to true), detection = CarDetection.NoAnswer)

                setup.viewModel.onIntent(OnboardingIntent.Detect)

                setup.state.detection shouldBe Detection.NoAnswer
            }
        }

        context("the dongle test") {
            beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
            afterTest { Dispatchers.resetMain() }

            fun atDongleStep(setup: Setup): Setup = setup.apply {
                viewModel.onIntent(OnboardingIntent.ConnectionDone(dongle = true))
                viewModel.onIntent(OnboardingIntent.PickCar(zoe))
                viewModel.onIntent(OnboardingIntent.Next)
            }

            should("follow the car step only with a dongle saved") {
                atDongleStep(Setup(mapOf("appDisclaimerSeen" to true))).state.step shouldBe OnboardingStep.DONGLE
            }

            should("show the measured speed, then finish") {
                val measured = DongleCheck.InitFailed("no prompt")
                val setup = atDongleStep(Setup(mapOf("appDisclaimerSeen" to true), check = measured))

                setup.viewModel.onIntent(OnboardingIntent.CheckDongle)

                setup.state.checking shouldBe false
                setup.state.check shouldBe measured
                setup.viewModel.onIntent(OnboardingIntent.Next)
                setup.viewModel.effects.first() shouldBe OnboardingEffect.Done
            }

            should("finish without the test when skipped, and go back to the car") {
                val skipped = atDongleStep(Setup(mapOf("appDisclaimerSeen" to true)))
                skipped.viewModel.onIntent(OnboardingIntent.Skip)
                skipped.viewModel.effects.first() shouldBe OnboardingEffect.Done
                skipped.state.check shouldBe null

                val back = atDongleStep(Setup(mapOf("appDisclaimerSeen" to true)))
                back.viewModel.onIntent(OnboardingIntent.Back)
                back.state.step shouldBe OnboardingStep.CAR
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
