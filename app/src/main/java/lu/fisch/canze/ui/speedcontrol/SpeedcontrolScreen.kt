package lu.fisch.canze.ui.speedcontrol

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The average speed screen (was `SpeedcontrolActivity`). */
@Composable
fun SpeedcontrolRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    texts: SpeedcontrolTexts = rememberSpeedcontrolTexts(),
    viewModel: SpeedcontrolViewModel = viewModel {
        SpeedcontrolViewModel(
            CanZeApplication.container.observeSpeedcontrol,
            CanZeApplication.container.milesMode(),
            texts,
            showDetails = BuildConfig.BRANCH != "master",
            sdk = Build.VERSION.SDK_INT,
        )
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Speedcontrol.title, onBack, onBluetoothClick, modifier) {
        SpeedcontrolScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/** The units and the date format `SpeedcontrolActivity` read from the resources. */
@Composable
internal fun rememberSpeedcontrolTexts() = SpeedcontrolTexts(
    km = stringResource(R.string.unit_Km),
    mi = stringResource(R.string.unit_Mi),
    kmh = stringResource(R.string.unit_SpeedKm),
    mih = stringResource(R.string.unit_SpeedMi),
    dateFormat = stringResource(R.string.format_YMDHM),
)

/**
 * `activity_speedcontrol.xml` 1:1: title, the average speed and its unit centred at the top; the
 * log, the details and the debug line at the bottom. A tap anywhere (re)starts the measurement.
 */
@Composable
fun SpeedcontrolScreen(state: SpeedcontrolState, onIntent: (SpeedcontrolIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                onIntent(SpeedcontrolIntent.Start)
            },
    ) {
        SpeedSection(state, Modifier.align(Alignment.TopCenter))
        LogSection(state, debugText, Modifier.align(Alignment.BottomStart))
    }
}

/** Title, the average speed and its unit, centred. */
@Composable
private fun SpeedSection(state: SpeedcontrolState, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    val text = CanzeTheme.text
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ViewText(stringResource(R.string.label_averageSpeed), Modifier.padding(top = spacing.titleTop), style = text.valueLarge)
        ViewText(
            state.speed,
            Modifier.padding(top = spacing.extraLarge).height(CanzeTheme.dimens.speedValueHeight),
            style = text.displayLarge,
            textAlign = TextAlign.Center,
        )
        ViewText(state.unit ?: stringResource(R.string.label_TapToStart), Modifier.padding(top = spacing.edge), style = text.medium)
    }
}

/** The log of measured speeds, the details line and the debug line at the bottom left. */
@Composable
private fun LogSection(state: SpeedcontrolState, debugText: String, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    Column(modifier) {
        ViewText(state.log, Modifier.padding(start = spacing.wide, bottom = spacing.wide), maxLines = LOG_LINES)
        val details = when (val d = state.details) {
            is SpeedDetails.Text -> d.text
            is SpeedDetails.Message -> stringResource(d.id)
        }
        ViewText(details, Modifier.padding(start = spacing.wide, bottom = spacing.wide))
        DebugLine(debugText, Modifier.padding(start = spacing.edge, bottom = spacing.edge))
    }
}

/** `android:maxLines` of the log. */
private const val LOG_LINES = 5

@PreviewAll
@Composable
private fun SpeedcontrolScreenPreview() = CanzePreview {
    SpeedcontrolScreen(
        state = SpeedcontrolState(
            speed = "87",
            unit = " km/h",
            log = "2026-11-07 10:12:13: 92 km/h",
            details = SpeedDetails.Message(R.string.message_gotsecond),
        ),
        onIntent = {},
        debugText = "#Debug",
    )
}
