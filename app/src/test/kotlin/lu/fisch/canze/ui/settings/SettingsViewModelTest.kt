package lu.fisch.canze.ui.settings

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.R
import lu.fisch.canze.data.settings.DataStoreSettingsRepository
import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.domain.logging.NoOpLogger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.settings.BleDongle
import lu.fisch.canze.domain.settings.BleScanFailedException
import lu.fisch.canze.domain.settings.BluetoothState
import lu.fisch.canze.domain.settings.DongleFinder
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.StartupScreens
import lu.fisch.canze.domain.settings.UiStyle

/** `SettingsActivity.SettingsFragment` as a ViewModel: what it shows, stores at once and on save. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        val paired = SettingChoice("KONNWEI\n00:11:22:33:44:55", "00:11:22:33:44:55")
        val usb = SettingChoice("USB: 0x0403/0x6001 (Port 0)\nFtdiSerialDriver", "USB:1002:0")

        fun dongles(bluetooth: BluetoothState = BluetoothState.ON, canScan: Boolean = true): DongleFinder = mockk {
            every { bluetoothState() } returns bluetooth
            every { pairedDevices() } returns listOf(paired)
            every { usbDevices() } returns listOf(usb)
            every { canScan() } returns canScan
        }

        val startupScreens = mockk<StartupScreens> {
            every { choices() } returns listOf(
                SettingChoice("-- Main --", "tab:main"),
                SettingChoice("CONSUMPTION", "consumption"),
                SettingChoice("-- Technical --", "tab:technical"),
                SettingChoice("CHARGING TECH", "charging_tech"),
            )
            every { menuOf("consumption") } returns HomeTab.MAIN
            every { menuOf("charging_tech") } returns HomeTab.TECHNICAL
            every { menuOf("bogus") } returns null
        }

        class Setup(stored: Map<String, Any> = emptyMap(), val dongles: DongleFinder = dongles(), storage: Boolean = true, guide: Boolean = false) {
            val settings: DataStoreSettingsRepository = inMemorySettings(stored)
            val messages = mockk<UserMessages>(relaxed = true)
            var cleared = 0
            val viewModel = SettingsViewModel(
                settings = settings,
                dongles = dongles,
                startupScreens = startupScreens,
                app = SettingsAppInfo("Version:1.68", storageAvailable = { storage }, clearCachedData = { cleared++ }),
                messages = messages,
                logger = NoOpLogger,
                connectionGuide = guide,
            )
            val state get() = viewModel.state.value
        }

        val wifi = mapOf(
            "btDeviceName" to "WiFi ELM327\n192.168.0.10:35000",
            "btDeviceAddress" to "10.0.2.2:35000",
            "btDeviceType" to "ELM327Wifi",
        )

        context("opening") {
            should("list the paired devices, HTTP, WiFi, scan, pair and the USB ports") {
                Setup().state.devices.map { it.value } shouldContainExactly listOf(
                    paired.value,
                    "Http",
                    SettingsViewModel.VALUE_WIFI,
                    SettingsViewModel.VALUE_SCAN_BLE,
                    SettingsViewModel.VALUE_PAIR_NEW,
                    usb.value,
                )
            }

            should("show the stored WiFi dongle with the address the user entered, and store type and ISOTP") {
                val setup = Setup(wifi)

                setup.state.device shouldBe SettingsViewModel.VALUE_WIFI
                setup.state.deviceAddress shouldBe "10.0.2.2:35000"
                setup.state.deviceAddressEnabled shouldBe true
                setup.state.deviceType shouldBe "ELM327Wifi"
                setup.state.isotpFields shouldBe true
                setup.settings[SettingKeys.useIsotpFields] shouldBe true
            }

            should("show the HTTP gateway with the gateway URL as address") {
                val setup = Setup(mapOf("btDeviceName" to "HTTP Gateway\n-", "btHttpGateway" to "https://gw"))

                setup.state.device shouldBe "Http"
                setup.state.deviceAddress shouldBe "https://gw"
                setup.state.deviceAddressEnabled shouldBe true
                setup.state.deviceType shouldBe "Http"
                setup.settings[SettingKeys.deviceAddress] shouldBe "https://gw"
            }

            should("list a BLE dongle chosen before under its name") {
                val setup = Setup(mapOf("btDeviceName" to "Vgate (BLE)\nAA:BB", "btDeviceAddress" to "BLE:AA:BB", "btDeviceType" to "ELM327Ble"))

                setup.state.devices.first { it.value == "BLE:AA:BB" }.label shouldBe "Vgate (BLE)\nAA:BB"
                setup.state.device shouldBe "BLE:AA:BB"
                setup.state.deviceType shouldBe "ELM327Ble"
                setup.state.deviceAddressEnabled shouldBe false
            }

            should("pick the first entry without a stored address") {
                val setup = Setup()

                setup.state.device shouldBe paired.value
                setup.state.deviceType shouldBe "ELM327"
            }

            should("read the other settings with the screen's defaults") {
                val state = Setup().state

                state.carModel shouldBe CarInfo.CAR_ZOE_Q210.toInt()
                state.safeDrivingMode shouldBe true
                state.toastLevel shouldBe MessageLevel.DEFAULT
                state.startup shouldBe "tab:main"
                state.versionInfo shouldBe "Version:1.68"
            }

            should("select the stored startup tab or screen") {
                Setup(mapOf("displayStartupTab" to "technical")).state.startup shouldBe "tab:technical"
                Setup(mapOf("displayStartupScreen" to "charging_tech")).state.startup shouldBe "charging_tech"
            }

            should("ask to switch Bluetooth on, or tell there is none") {
                runTest {
                    val off = Setup(dongles = dongles(BluetoothState.OFF))
                    off.viewModel.effects.first() shouldBe SettingsEffect.RequestEnableBluetooth

                    val missing = Setup(dongles = dongles(BluetoothState.MISSING))
                    verify { missing.messages.show(UserMessage.Resource(R.string.toast_NoBluetooth)) }
                }
            }
        }

        context("the device list") {
            should("store address, type and ISOTP of a paired dongle at once, its name on save") {
                val setup = Setup(wifi)

                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, paired.value))

                setup.state.device shouldBe paired.value
                setup.settings[SettingKeys.deviceAddress] shouldBe paired.value
                setup.settings[SettingKeys.deviceType] shouldBe "ELM327"
                setup.settings[SettingKeys.deviceName] shouldBe wifi["btDeviceName"]

                setup.viewModel.onIntent(SettingsIntent.Done)
                setup.settings[SettingKeys.deviceName] shouldBe paired.label
            }

            should("store a picked USB port with its name at once") {
                val setup = Setup()

                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, usb.value))

                setup.settings[SettingKeys.deviceName] shouldBe usb.label
                setup.settings[SettingKeys.deviceAddress] shouldBe usb.value
                setup.settings[SettingKeys.deviceType] shouldBe "USB"
            }

            should("use the default WiFi address unless WiFi was stored with an address") {
                val setup = Setup()

                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_WIFI))
                setup.state.deviceAddress shouldBe SettingsViewModel.VALUE_WIFI

                setup.viewModel.onIntent(SettingsIntent.SetDeviceAddress("WIFI:10.0.0.1:35000"))
                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_WIFI))
                setup.state.deviceAddress shouldBe "WIFI:10.0.0.1:35000"
                setup.settings[SettingKeys.deviceAddress] shouldBe "WIFI:10.0.0.1:35000"
            }

            should("open Android's Bluetooth settings for a new pairing and keep the device") {
                runTest {
                    val setup = Setup(wifi)

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_PAIR_NEW))

                    setup.viewModel.effects.first() shouldBe SettingsEffect.OpenBluetoothSettings
                    setup.state.device shouldBe SettingsViewModel.VALUE_WIFI
                }
            }

            should("store the HTTP gateway address as https on save") {
                val setup = Setup()

                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, "Http"))
                setup.viewModel.onIntent(SettingsIntent.SetDeviceAddress("http://gw:8080"))
                setup.viewModel.onIntent(SettingsIntent.Done)

                setup.settings[SettingKeys.deviceName] shouldBe "HTTP Gateway\n-"
                setup.settings[SettingKeys.httpGateway] shouldBe "https://gw:8080"
            }
        }

        context("the BLE scan") {
            should("ask for the permission first and tell when it is refused") {
                runTest {
                    val setup = Setup(dongles = dongles(canScan = false))

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_SCAN_BLE))
                    setup.viewModel.effects.first() shouldBe SettingsEffect.RequestScanPermission

                    setup.viewModel.onIntent(SettingsIntent.ScanPermissionResult(granted = false))
                    verify { setup.messages.show(UserMessage.Text("Bluetooth scan permission is needed to find BLE dongles")) }
                    setup.state.bleScan shouldBe null
                }
            }

            should("list likely OBD dongles first, each once, and stop after 15 s") {
                runTest {
                    val results = MutableSharedFlow<BleDongle>()
                    val setup = Setup(dongles = dongles().also { every { it.scanBle() } returns results })

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_SCAN_BLE))
                    results.emit(BleDongle("Phone ", "11:22"))
                    results.emit(BleDongle("Vgate iCar Pro", "AA:BB"))
                    results.emit(BleDongle("Phone", "11:22"))

                    setup.state.bleScan?.dongles?.map { it.label } shouldBe listOf("Vgate iCar Pro (BLE)\nAA:BB", "Phone (BLE)\n11:22")
                    setup.state.bleScan?.searching shouldBe true

                    advanceTimeBy(SettingsViewModel.BLE_SCAN_DURATION_MS + 1)
                    setup.state.bleScan?.searching shouldBe false
                    results.subscriptionCount.value shouldBe 0
                }
            }

            should("store a picked dongle at once and list it") {
                runTest {
                    val results = MutableSharedFlow<BleDongle>()
                    val setup = Setup(dongles = dongles().also { every { it.scanBle() } returns results })
                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_SCAN_BLE))
                    results.emit(BleDongle("Vgate", "AA:BB"))

                    setup.viewModel.onIntent(SettingsIntent.PickBleDongle(0))

                    setup.state.bleScan shouldBe null
                    results.subscriptionCount.value shouldBe 0
                    setup.state.device shouldBe "BLE:AA:BB"
                    setup.state.devices.first { it.value == "BLE:AA:BB" }.label shouldBe "Vgate (BLE)\nAA:BB"
                    setup.settings[SettingKeys.deviceName] shouldBe "Vgate (BLE)\nAA:BB"
                    setup.settings[SettingKeys.deviceType] shouldBe "ELM327Ble"
                }
            }

            should("tell when the scan fails and keep searching until the time is up") {
                runTest {
                    val setup = Setup(dongles = dongles().also { every { it.scanBle() } returns flow { throw BleScanFailedException(2) } })

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_SCAN_BLE))

                    verify { setup.messages.show(UserMessage.Text("BLE scan failed (2)")) }
                    setup.state.bleScan?.searching shouldBe true
                    advanceUntilIdle()
                    setup.state.bleScan?.searching shouldBe false
                }
            }
        }

        context("the switches") {
            should("store a switch at once") {
                val setup = Setup()

                setup.viewModel.onIntent(SettingsIntent.Toggle(SwitchSetting.MILES, true))

                setup.state.miles shouldBe true
                setup.settings[SettingKeys.useMiles] shouldBe true
            }

            should("warn when the safe driving mode goes off; No switches it on again, dismissing keeps it off") {
                val setup = Setup()

                setup.viewModel.onIntent(SettingsIntent.Toggle(SwitchSetting.SAFE_DRIVING_MODE, false))
                setup.state.dialog shouldBe SettingsDialog.SafeModeWarning
                setup.settings[SettingKeys.safeDrivingMode] shouldBe false

                setup.viewModel.onIntent(SettingsIntent.AnswerWarning(yes = false))
                setup.state.safeDrivingMode shouldBe true
                setup.settings[SettingKeys.safeDrivingMode] shouldBe true
                setup.state.dialog shouldBe null

                setup.viewModel.onIntent(SettingsIntent.Toggle(SwitchSetting.SAFE_DRIVING_MODE, false))
                setup.viewModel.onIntent(SettingsIntent.DismissDialog)
                setup.state.safeDrivingMode shouldBe false
            }

            should("warn when the background mode goes on; Yes keeps it") {
                val setup = Setup()

                setup.viewModel.onIntent(SettingsIntent.Toggle(SwitchSetting.BACKGROUND_MODE, true))
                setup.state.dialog shouldBe SettingsDialog.BackgroundModeWarning
                setup.viewModel.onIntent(SettingsIntent.AnswerWarning(yes = true))

                setup.settings[SettingKeys.backgroundMode] shouldBe true
                setup.viewModel.onIntent(SettingsIntent.Toggle(SwitchSetting.BACKGROUND_MODE, false))
                setup.state.dialog shouldBe null
            }

            should("switch a log off again without storage") {
                val setup = Setup(storage = false)

                setup.viewModel.onIntent(SettingsIntent.Toggle(SwitchSetting.DEBUG_LOG, true))
                setup.state.dialog shouldBe SettingsDialog.NoStorage(SwitchSetting.DEBUG_LOG)
                setup.viewModel.onIntent(SettingsIntent.AnswerWarning(yes = true))

                setup.state.debugLog shouldBe false
                setup.settings[SettingKeys.debugLog] shouldBe false
            }
        }

        context("leaving") {
            should("store the lists on Done and close") {
                runTest {
                    val setup = Setup(mapOf("displayStartupScreen" to "charging_tech", "btDeviceChoice" to "x"))

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.CAR_MODEL, CarInfo.CAR_X10PH2.toString()))
                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.TOAST_LEVEL, "1"))
                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.STARTUP, "tab:technical"))
                    setup.settings[SettingKeys.carModel] shouldBe null

                    setup.viewModel.onIntent(SettingsIntent.Done)

                    setup.viewModel.effects.first() shouldBe SettingsEffect.Close(saved = true)
                    setup.settings[SettingKeys.carModel] shouldBe CarInfo.CAR_X10PH2.toInt()
                    setup.settings[SettingKeys.toastLevel] shouldBe MessageLevel.DONGLE.value
                    setup.settings[SettingKeys.startupTab] shouldBe "technical"
                    setup.settings[SettingKeys.startupScreen] shouldBe null
                    setup.settings[SettingKeys.deviceChoice] shouldBe null
                }
            }

            should("store and apply a picked UI style at once, an unknown one changes nothing") {
                runTest {
                    val setup = Setup()

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.UI_STYLE, "nonsense"))
                    setup.state.uiStyle shouldBe UiStyle.MODERN
                    setup.settings[SettingKeys.uiStyle] shouldBe null

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.UI_STYLE, "classic"))

                    setup.viewModel.effects.first() shouldBe SettingsEffect.ApplyAppearance
                    setup.settings[SettingKeys.uiStyle] shouldBe "classic"
                }
            }

            should("store and apply a picked theme at once, with the lists picked before it") {
                runTest {
                    val setup = Setup()

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.CAR_MODEL, CarInfo.CAR_X10PH2.toString()))
                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.THEME, "dynamic"))

                    setup.viewModel.effects.first() shouldBe SettingsEffect.ApplyAppearance
                    setup.settings[SettingKeys.themeMode] shouldBe "dynamic"
                    // a new night mode recreates the activity: nothing picked so far is lost
                    setup.settings[SettingKeys.carModel] shouldBe CarInfo.CAR_X10PH2.toInt()
                }
            }

            should("not save or apply the theme it already has") {
                runTest {
                    val setup = Setup()

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.THEME, setup.state.theme.key))

                    setup.settings[SettingKeys.themeMode] shouldBe null
                }
            }

            should("store the eco limit with the high limit coerced above it") {
                runTest {
                    val setup = Setup(mapOf("drivingHighLimitKw" to 20))

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.ECO_LIMIT, "25"))
                    setup.state.ecoLimitKw shouldBe 25
                    setup.state.highLimitKw shouldBe 30

                    setup.viewModel.onIntent(SettingsIntent.Done)

                    setup.settings[SettingKeys.ecoLimitKw] shouldBe 25
                    setup.settings[SettingKeys.highLimitKw] shouldBe 30
                }
            }

            should("store the high limit with the eco limit coerced below it") {
                runTest {
                    val setup = Setup(mapOf("drivingEcoLimitKw" to 30))

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.HIGH_LIMIT, "20"))
                    setup.state.ecoLimitKw shouldBe 30
                    setup.state.highLimitKw shouldBe 35

                    setup.viewModel.onIntent(SettingsIntent.Done)

                    setup.settings[SettingKeys.ecoLimitKw] shouldBe 30
                    setup.settings[SettingKeys.highLimitKw] shouldBe 35
                }
            }

            should("ignore a non-numeric eco or high limit") {
                val setup = Setup()

                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.ECO_LIMIT, "nonsense"))
                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.HIGH_LIMIT, ""))

                setup.state.ecoLimitKw shouldBe 15
                setup.state.highLimitKw shouldBe 40
            }

            should("show the stored eco limits with the rules applied") {
                val state = Setup(mapOf("drivingEcoLimitKw" to 40, "drivingHighLimitKw" to 10)).state

                state.ecoLimitKw shouldBe 30
                state.highLimitKw shouldBe 35
            }

            should("store a startup screen with its tab, or without one") {
                val setup = Setup(mapOf("displayStartupTab" to "experimental"))

                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.STARTUP, "charging_tech"))
                setup.viewModel.onIntent(SettingsIntent.Done)
                setup.settings.startupScreen shouldBe "charging_tech"
                setup.settings.startupTab shouldBe HomeTab.TECHNICAL

                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.STARTUP, "bogus"))
                setup.viewModel.onIntent(SettingsIntent.Done)
                setup.settings.startupScreen shouldBe "bogus"
                setup.settings.startupTab shouldBe null
            }

            should("not store the lists on Cancel") {
                runTest {
                    val setup = Setup()

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.CAR_MODEL, CarInfo.CAR_X10PH2.toString()))
                    setup.viewModel.onIntent(SettingsIntent.Cancel)

                    setup.viewModel.effects.first() shouldBe SettingsEffect.Close(saved = false)
                    setup.settings[SettingKeys.carModel] shouldBe null
                }
            }

            should("clear the settings and the cached data") {
                val setup = Setup(mapOf("carModel" to 2, "appVersion" to "1.68"))

                setup.viewModel.onIntent(SettingsIntent.ClearCache)

                setup.settings[SettingKeys.appVersion] shouldBe null
                setup.cleared shouldBe 1
                verify { setup.messages.show(UserMessage.Resource(R.string.toast_CacheCleared)) }
            }

            should("open the custom buttons") {
                runTest {
                    val setup = Setup()

                    setup.viewModel.onIntent(SettingsIntent.ConfigureCustomButtons)

                    setup.viewModel.effects.first() shouldBe SettingsEffect.OpenCustomButtons
                }
            }
        }

        context("the guide") {
            should("save and close when a dongle is picked") {
                runTest {
                    val setup = Setup(guide = true)
                    setup.state.dialog shouldBe SettingsDialog.Choice(ChoiceSetting.DEVICE)

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, paired.value))

                    setup.viewModel.effects.first() shouldBe SettingsEffect.Close(saved = true)
                    setup.settings[SettingKeys.deviceName] shouldBe paired.label
                    setup.settings[SettingKeys.deviceAddress] shouldBe paired.value
                }
            }

            should("save and close when a scanned BLE dongle is picked, and list the ways again when the scan is cancelled") {
                runTest {
                    val results = MutableSharedFlow<BleDongle>()
                    val setup = Setup(dongles = dongles().also { every { it.scanBle() } returns results }, guide = true)
                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_SCAN_BLE))
                    setup.viewModel.onIntent(SettingsIntent.CancelBleScan)
                    setup.state.dialog shouldBe SettingsDialog.Choice(ChoiceSetting.DEVICE)

                    setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, SettingsViewModel.VALUE_SCAN_BLE))
                    results.emit(BleDongle("Vgate", "AA:BB"))
                    setup.viewModel.onIntent(SettingsIntent.PickBleDongle(0))

                    setup.viewModel.effects.first() shouldBe SettingsEffect.Close(saved = true)
                    setup.settings[SettingKeys.deviceType] shouldBe "ELM327Ble"
                }
            }

            should("end when the list is dismissed: the settings stay open as usual") {
                val setup = Setup(guide = true)

                setup.viewModel.onIntent(SettingsIntent.DismissDialog)
                setup.viewModel.onIntent(SettingsIntent.Pick(ChoiceSetting.DEVICE, paired.value))

                setup.state.dialog shouldBe null
                setup.state.device shouldBe paired.value
            }

            should("not open a list without a guide") {
                Setup().state.dialog shouldBe null
            }
        }
    })
