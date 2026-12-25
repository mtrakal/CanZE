package lu.fisch.canze.ui.onboarding

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.CarDetection
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.elmtest.DongleCheck
import lu.fisch.canze.ui.main.AppPermissions
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The first start (design: canvas "CanZE redesign", row "First start"). [onDone] shows the home screen, [onCloseApp] leaves the app. */
@Composable
fun OnboardingRoute(
    onDone: () -> Unit,
    onCloseApp: () -> Unit,
    detectCar: suspend () -> CarDetection,
    checkDongle: suspend () -> DongleCheck,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = LocalContext.current.applicationContext.let { context ->
        viewModel {
            OnboardingViewModel(
                CanZeApplication.container.settingsRepository,
                bluetoothAllowed = {
                    AppPermissions.hasBluetoothAccess(Build.VERSION.SDK_INT) {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                },
                detectCar = detectCar,
                checkDongle = checkDongle,
            )
        }
    },
) {
    val context = LocalContext.current.applicationContext
    val state by viewModel.state.collectAsStateWithLifecycle()
    val done by rememberUpdatedState(onDone)
    val closeApp by rememberUpdatedState(onCloseApp)
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        viewModel.onIntent(OnboardingIntent.PermissionsResult(results.values.all { it }))
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                OnboardingEffect.CloseApp -> closeApp()

                OnboardingEffect.Done -> done()

                OnboardingEffect.RequestBluetooth -> {
                    val missing = AppPermissions.bluetoothToRequest(Build.VERSION.SDK_INT) {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isEmpty()) {
                        viewModel.onIntent(OnboardingIntent.PermissionsResult(true))
                    } else {
                        permissions.launch(missing.toTypedArray())
                    }
                }
            }
        }
    }
    OnboardingScreen(state, viewModel::onIntent, modifier) { OnboardingConnectionRoute(viewModel::onIntent) }
}

/** The steps; [connection] needs the settings' ViewModel, see [OnboardingConnectionRoute]. */
@Composable
fun OnboardingScreen(
    state: OnboardingState,
    onIntent: (OnboardingIntent) -> Unit,
    modifier: Modifier = Modifier,
    connection: @Composable () -> Unit,
) {
    BackHandler(enabled = state.step != OnboardingStep.TERMS) { onIntent(OnboardingIntent.Back) }
    AnimatedContent(state.step, modifier.fillMaxSize(), label = "onboarding step") { step ->
        when (step) {
            OnboardingStep.TERMS -> TermsStep(onIntent)
            OnboardingStep.CAR -> CarStep(state, onIntent)
            OnboardingStep.PERMISSIONS -> PermissionsStep(state.bluetoothAllowed, onIntent)
            OnboardingStep.CONNECTION -> connection()
            OnboardingStep.DONGLE -> DongleStep(state, onIntent)
        }
    }
}

@Composable
private fun TermsStep(onIntent: (OnboardingIntent) -> Unit) {
    var fullTerms by rememberSaveable { mutableStateOf(false) }
    OnboardingStepLayout(
        step = OnboardingStep.TERMS,
        icon = null,
        title = stringResource(R.string.onboarding_welcome_title),
        text = stringResource(R.string.onboarding_welcome_text),
        start = StepButton(stringResource(R.string.onboarding_decline), { onIntent(OnboardingIntent.Decline) }),
        end = StepButton(stringResource(R.string.onboarding_accept), { onIntent(OnboardingIntent.Accept) }),
    ) {
        val scheme = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxWidth().clip(OnboardingDimens.card).background(scheme.surfaceContainer).padding(OnboardingDimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(OnboardingDimens.cardGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OnboardingDimens.cardGap)) {
                Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = scheme.primary)
                Text(stringResource(R.string.onboarding_terms_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(R.string.onboarding_terms_risk), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Text(stringResource(R.string.onboarding_terms_driving), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            TextButton({ fullTerms = true }, Modifier.heightIn(min = OnboardingDimens.minTouch)) { Text(stringResource(R.string.onboarding_terms_full)) }
        }
    }
    if (fullTerms) {
        AlertDialog(
            onDismissRequest = { fullTerms = false },
            confirmButton = { TextButton({ fullTerms = false }) { Text(stringResource(android.R.string.ok)) } },
            title = { Text(stringResource(R.string.prompt_Disclaimer)) },
            text = {
                Text(
                    AnnotatedString.fromHtml(stringResource(R.string.prompt_DisclaimerText)),
                    Modifier.verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
        )
    }
}

/** A car of the list; [detail] is a model code, [detailRes] a translated text. */
internal data class CarOption(val car: Int, val name: String, val detail: String = "", @param:StringRes val detailRes: Int = 0)

/** The supported cars by group (Twingo and Twizy are not supported, so not offered). */
internal val CAR_GROUPS: List<Pair<Int, List<CarOption>>> = listOf(
    R.string.onboarding_group_zoe_ph2 to listOf(CarOption(CarInfo.CAR_X10PH2.toInt(), "ZOE R110 / R135", detailRes = R.string.onboarding_car_ze50)),
    R.string.onboarding_group_zoe_ph1 to listOf(
        CarOption(CarInfo.CAR_ZOE_R90.toInt(), "ZOE R90 / R110", "ZE40"),
        CarOption(CarInfo.CAR_ZOE_Q90.toInt(), "ZOE Q90", "ZE40"),
        CarOption(CarInfo.CAR_ZOE_R240.toInt(), "ZOE R240", "ZE22"),
        CarOption(CarInfo.CAR_ZOE_Q210.toInt(), "ZOE Q210", "ZE22"),
    ),
    R.string.onboarding_group_dacia to listOf(CarOption(CarInfo.CAR_SPRING.toInt(), "Dacia Spring", detailRes = R.string.onboarding_car_spring)),
)

@Composable
private fun CarStep(state: OnboardingState, onIntent: (OnboardingIntent) -> Unit) {
    val car = state.car
    val detected = (state.detection as? Detection.Found)?.cars.orEmpty()
    OnboardingStepLayout(
        step = OnboardingStep.CAR,
        icon = R.drawable.ic_car,
        title = stringResource(R.string.onboarding_car_title),
        text = stringResource(R.string.onboarding_car_text),
        start = StepButton(stringResource(R.string.onboarding_back), { onIntent(OnboardingIntent.Back) }),
        end = StepButton(
            stringResource(if (state.dongle) R.string.onboarding_continue else R.string.onboarding_finish),
            { onIntent(OnboardingIntent.Next) },
            enabled = car != null,
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(OnboardingDimens.rowGap)) {
            if (state.dongle) DetectCard(state.detection, onIntent)
            CAR_GROUPS.forEach { (group, cars) ->
                GroupLabel(stringResource(group))
                cars.forEach { option ->
                    val selected = option.car == car
                    val detail = if (option.detailRes != 0) stringResource(option.detailRes) else option.detail
                    ChoiceRow(
                        title = option.name,
                        detail = if (option.car in detected) stringResource(R.string.onboarding_detected_detail, detail) else detail,
                        selected = selected,
                        onClick = { onIntent(OnboardingIntent.PickCar(option.car)) },
                        leading = { RadioButton(selected = selected, onClick = null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Detects the car through the dongle of the connection step and says what it found. */
@Composable
private fun DetectCard(detection: Detection?, onIntent: (OnboardingIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(OnboardingDimens.card).background(scheme.surfaceContainer).padding(OnboardingDimens.cardPadding),
        verticalArrangement = Arrangement.spacedBy(OnboardingDimens.cardGap),
    ) {
        Text(stringResource(R.string.onboarding_detect_title), style = MaterialTheme.typography.titleMedium)
        val text = when (detection) {
            null -> R.string.onboarding_detect_text
            Detection.Running -> R.string.onboarding_detect_running
            is Detection.Found -> if (detection.cars.size == 1) R.string.onboarding_detect_found else R.string.onboarding_detect_found_pick
            Detection.NoConnection -> R.string.onboarding_detect_no_connection
            Detection.NoAnswer -> R.string.onboarding_detect_no_answer
        }
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        if (detection == Detection.Running) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            FilledTonalButton({ onIntent(OnboardingIntent.Detect) }, Modifier.heightIn(min = OnboardingDimens.minTouch)) {
                Text(stringResource(if (detection == null) R.string.onboarding_detect else R.string.onboarding_detect_again))
            }
        }
    }
}

@Composable
private fun PermissionsStep(bluetoothAllowed: Boolean, onIntent: (OnboardingIntent) -> Unit) {
    OnboardingStepLayout(
        step = OnboardingStep.PERMISSIONS,
        icon = R.drawable.ic_bluetooth,
        title = stringResource(R.string.onboarding_permissions_title),
        text = stringResource(R.string.onboarding_permissions_text),
        start = StepButton(stringResource(R.string.onboarding_skip), { onIntent(OnboardingIntent.Skip) }).takeUnless { bluetoothAllowed },
        end = StepButton(
            stringResource(if (bluetoothAllowed) R.string.onboarding_continue else R.string.onboarding_allow),
            { onIntent(OnboardingIntent.Next) },
        ),
        onBack = { onIntent(OnboardingIntent.Back) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(OnboardingDimens.cardGap)) {
            PermissionCard(
                painterResource(R.drawable.ic_bluetooth),
                stringResource(R.string.onboarding_permission_nearby),
                stringResource(R.string.onboarding_permission_nearby_text),
                stringResource(if (bluetoothAllowed) R.string.onboarding_permission_allowed else R.string.onboarding_permission_not_allowed),
                highlighted = bluetoothAllowed,
            )
            PermissionCard(
                painterResource(R.drawable.ic_wifi),
                stringResource(R.string.onboarding_permission_network),
                stringResource(R.string.onboarding_permission_network_text),
                stringResource(R.string.onboarding_permission_network_later),
                highlighted = false,
            )
        }
    }
}

@Composable
private fun PermissionCard(icon: Painter, title: String, text: String, status: String, highlighted: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(OnboardingDimens.card).background(scheme.surfaceContainer).padding(OnboardingDimens.cardPadding),
        horizontalArrangement = Arrangement.spacedBy(OnboardingDimens.cardPadding),
    ) {
        Box(Modifier.size(OnboardingDimens.badge).clip(CircleShape).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = scheme.onSecondaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OnboardingDimens.textGap)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            StatusChip(status, highlighted)
        }
    }
}

@Composable
private fun StatusChip(text: String, highlighted: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(
        (
            if (highlighted) {
                Modifier.clip(shape).background(scheme.primaryContainer)
            } else {
                Modifier.border(1.dp, scheme.outlineVariant, shape)
            }
            ).padding(horizontal = OnboardingDimens.chipPadding, vertical = OnboardingDimens.textGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OnboardingDimens.textGap),
    ) {
        if (highlighted) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(OnboardingDimens.chipIcon), tint = scheme.onPrimaryContainer)
        }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        )
    }
}

/** A button of the bottom bar. */
internal data class StepButton(val label: String, val onClick: () -> Unit, val enabled: Boolean = true)

/** The frame of a step: progress, icon, title and text, [content], the bottom bar with [start] (text) and [end] (filled). */
@Composable
internal fun OnboardingStepLayout(
    step: OnboardingStep,
    @DrawableRes icon: Int?,
    title: String,
    text: String,
    start: StepButton?,
    end: StepButton,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val number = step.ordinal + 1
    val count = OnboardingStep.entries.size
    // the Surface sets the content colour: texts without a colour of their own are onSurface (dark theme too)
    Surface(modifier.fillMaxSize(), color = scheme.surface, contentColor = scheme.onSurface) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = OnboardingDimens.minTouch).padding(horizontal = OnboardingDimens.screenPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OnboardingDimens.cardGap),
            ) {
                LinearProgressIndicator(
                    progress = { number.toFloat() / count },
                    modifier = Modifier.weight(1f),
                    color = scheme.primary,
                    trackColor = scheme.surfaceContainerHighest,
                )
                Text(stringResource(R.string.onboarding_step, number, count), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = OnboardingDimens.screenPadding),
                verticalArrangement = Arrangement.spacedBy(OnboardingDimens.sectionGap),
            ) {
                Spacer(Modifier.size(OnboardingDimens.textGap))
                if (icon == null) {
                    Box(Modifier.size(OnboardingDimens.logo).clip(OnboardingDimens.logoShape).background(scheme.primary), contentAlignment = Alignment.Center) {
                        Text("Z", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                    }
                } else {
                    Box(
                        Modifier.size(OnboardingDimens.hero).clip(OnboardingDimens.heroShape).background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(icon), contentDescription = null, tint = scheme.onPrimaryContainer)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(OnboardingDimens.cardGap)) {
                    Text(title, style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface)
                    Text(text, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                }
                content()
                Spacer(Modifier.size(OnboardingDimens.textGap))
            }
            Row(
                Modifier.fillMaxWidth().padding(OnboardingDimens.screenPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    start != null -> TextButton(start.onClick, Modifier.heightIn(min = OnboardingDimens.minTouch), enabled = start.enabled) {
                        Text(start.label)
                    }

                    onBack != null -> TextButton(onBack, Modifier.heightIn(min = OnboardingDimens.minTouch)) { Text(stringResource(R.string.onboarding_back)) }
                }
                Spacer(Modifier.weight(1f))
                Button(end.onClick, Modifier.heightIn(min = OnboardingDimens.minTouch), enabled = end.enabled) { Text(end.label) }
            }
        }
    }
}

@PreviewAll
@Composable
private fun OnboardingTermsPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { OnboardingScreen(OnboardingState(OnboardingStep.TERMS), {}) {} }
}

@PreviewAll
@Composable
private fun OnboardingCarPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { OnboardingScreen(OnboardingState(OnboardingStep.CAR, car = CarInfo.CAR_X10PH2.toInt()), {}) {} }
}

@PreviewAll
@Composable
private fun OnboardingCarDetectedPreview() = CanzePreview(showWholeScreen = true) {
    val cars = listOf(CarInfo.CAR_ZOE_R90.toInt(), CarInfo.CAR_ZOE_Q90.toInt())
    ModernTheme { OnboardingScreen(OnboardingState(OnboardingStep.CAR, dongle = true, detection = Detection.Found(cars)), {}) {} }
}

@PreviewAll
@Composable
private fun OnboardingPermissionsPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { OnboardingScreen(OnboardingState(OnboardingStep.PERMISSIONS, bluetoothAllowed = true), {}) {} }
}

@PreviewAll
@Composable
private fun OnboardingPermissionsMissingPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { OnboardingScreen(OnboardingState(OnboardingStep.PERMISSIONS), {}) {} }
}
