package lu.fisch.canze.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import lu.fisch.canze.R
import lu.fisch.canze.domain.elmtest.BusSpeed
import lu.fisch.canze.domain.elmtest.DongleCheck
import lu.fisch.canze.domain.elmtest.DongleReport
import lu.fisch.canze.domain.elmtest.DongleReportInfo
import lu.fisch.canze.domain.elmtest.DongleSpeed
import lu.fisch.canze.domain.elmtest.SmallSpeed
import lu.fisch.canze.domain.elmtest.SpeedLimit
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** Tests the dongle of the connection step and shows how fast it is (kept for the dongle statistics). */
@Composable
internal fun DongleStep(state: OnboardingState, onIntent: (OnboardingIntent) -> Unit) {
    OnboardingStepLayout(
        step = OnboardingStep.DONGLE,
        icon = R.drawable.ic_bluetooth,
        title = stringResource(R.string.onboarding_dongle_title),
        text = stringResource(R.string.onboarding_dongle_text),
        start = StepButton(stringResource(R.string.onboarding_skip), { onIntent(OnboardingIntent.Skip) }, enabled = !state.checking)
            .takeUnless { state.check is DongleCheck.Measured },
        end = StepButton(stringResource(R.string.onboarding_finish), { onIntent(OnboardingIntent.Next) }, enabled = !state.checking),
        onBack = { onIntent(OnboardingIntent.Back) },
    ) {
        val scheme = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxWidth().clip(OnboardingDimens.card).background(scheme.surfaceContainer).padding(OnboardingDimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(OnboardingDimens.cardGap),
        ) {
            Text(stringResource(R.string.onboarding_dongle_check_title), style = MaterialTheme.typography.titleMedium)
            val check = state.check
            when {
                state.checking -> DongleText(stringResource(R.string.onboarding_dongle_running))
                check == null -> DongleText(stringResource(R.string.onboarding_dongle_check_text))
                else -> DongleResult(check)
            }
            if (state.checking) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                FilledTonalButton({ onIntent(OnboardingIntent.CheckDongle) }, Modifier.heightIn(min = OnboardingDimens.minTouch)) {
                    Text(stringResource(if (check == null) R.string.onboarding_dongle_check else R.string.onboarding_detect_again))
                }
            }
        }
    }
}

@Composable
private fun DongleResult(check: DongleCheck) {
    when (check) {
        DongleCheck.NoConnection -> DongleText(stringResource(R.string.onboarding_detect_no_connection))

        DongleCheck.NotElm -> DongleText(stringResource(R.string.onboarding_dongle_not_elm))

        is DongleCheck.InitFailed -> DongleText(stringResource(R.string.onboarding_dongle_init_failed, check.problem))

        is DongleCheck.Measured -> {
            val speed = check.report.speed
            Text(stringResource(R.string.onboarding_dongle_works, speed.elmVersion), style = MaterialTheme.typography.bodyLarge)
            DongleText(stringResource(R.string.onboarding_dongle_round_trip, speed.small.msPerRequest, speed.small.requestsPerSecond))
            if (speed.busMeasured) {
                val bus = speed.withSpaces.takeIf { it.frames > 0 } ?: speed.withoutSpaces
                DongleText(stringResource(R.string.onboarding_dongle_bus, speed.withoutSpaces.framesPerSecond, bus.bytesPerSecond / BYTES_PER_KB))
            }
            val verdict = when {
                !speed.busMeasured -> R.string.onboarding_dongle_no_bus
                speed.limit == SpeedLimit.KEEPS_UP -> R.string.onboarding_dongle_keeps_up
                speed.limit == SpeedLimit.FIRMWARE -> R.string.onboarding_dongle_limit_firmware
                else -> R.string.onboarding_dongle_limit_link
            }
            DongleText(stringResource(verdict))
        }
    }
}

@Composable
private fun DongleText(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private const val BYTES_PER_KB = 1000.0

@PreviewAll
@Composable
private fun OnboardingDonglePreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { OnboardingScreen(OnboardingState(OnboardingStep.DONGLE, dongle = true), {}) {} }
}

@PreviewAll
@Composable
private fun OnboardingDongleMeasuredPreview() = CanzePreview(showWholeScreen = true) {
    val speed = DongleSpeed(
        link = "BT",
        elmVersion = "ELM327 v2.2",
        description = "",
        small = SmallSpeed(requests = 50, answered = 50, ms = 1092, bytes = 850),
        withoutSpaces = BusSpeed(spaces = false, frames = 8317, bytes = 146_830, ms = 5000, bufferFull = false),
        withSpaces = BusSpeed(spaces = true, frames = 8307, bytes = 211_635, ms = 5000, bufferFull = false),
        limit = SpeedLimit.KEEPS_UP,
    )
    val info = DongleReportInfo("0.0.9", car = null, connection = "ELM327", dongleName = "Android-Vlink", phone = "", androidSdk = 36)
    val check = DongleCheck.Measured(DongleReport(0, info, speed))
    ModernTheme { OnboardingScreen(OnboardingState(OnboardingStep.DONGLE, dongle = true, check = check), {}) {} }
}
