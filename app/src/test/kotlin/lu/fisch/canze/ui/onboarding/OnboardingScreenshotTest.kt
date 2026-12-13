package lu.fisch.canze.ui.onboarding

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.settings.SettingsViewModel
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The first start; compare with the canvas "CanZE redesign", row "First start". */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class OnboardingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val devices = listOf(
        SettingChoice("KONNWEI\n00:11:22:33:44:55", "00:11:22:33:44:55"),
        SettingChoice("WiFi ELM327\n192.168.0.10:35000", SettingsViewModel.VALUE_WIFI),
        SettingChoice("Vgate iCar Pro (BLE)\nAA:BB:CC:DD:EE:FF", "BLE:AA:BB:CC:DD:EE:FF"),
        SettingChoice("+ Scan for BLE dongles…\n", SettingsViewModel.VALUE_SCAN_BLE),
        SettingChoice("+ Pair new Bluetooth device…\n", SettingsViewModel.VALUE_PAIR_NEW),
        SettingChoice("USB: 0x0403/0x6001 (Port 0)\nFtdiSerialDriver", "USB:1002:0"),
    )

    private fun step(name: String, state: OnboardingState, dark: Boolean = true) = compose.screenshot(name, dark) {
        ModernTheme(darkTheme = dark) {
            OnboardingScreen(state, onIntent = {}) {
                OnboardingConnectionStep(ConnectionOptions.of(devices), "BLE:AA:BB:CC:DD:EE:FF", {}, {}, {}, {})
            }
        }
    }

    @Test
    fun terms() = step("Onboarding1Terms_dark", OnboardingState(OnboardingStep.TERMS))

    @Test
    fun permissions() = step("Onboarding2Permissions_dark", OnboardingState(OnboardingStep.PERMISSIONS, bluetoothAllowed = true))

    @Test
    fun connection() = step("Onboarding3Connection_dark", OnboardingState(OnboardingStep.CONNECTION))

    @Test
    fun car() = step("Onboarding4Car_dark", OnboardingState(OnboardingStep.CAR, car = CarInfo.CAR_X10PH2.toInt()))

    @Test
    fun carLight() = step("Onboarding4Car", OnboardingState(OnboardingStep.CAR, car = CarInfo.CAR_X10PH2.toInt()), dark = false)

    @Test
    fun carDetected() = step(
        "Onboarding4CarDetected_dark",
        OnboardingState(
            OnboardingStep.CAR,
            dongle = true,
            detection = Detection.Found(listOf(CarInfo.CAR_ZOE_R90.toInt(), CarInfo.CAR_ZOE_Q90.toInt())),
        ),
    )
}
