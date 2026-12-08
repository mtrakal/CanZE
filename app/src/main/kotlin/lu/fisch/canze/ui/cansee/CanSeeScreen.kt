package lu.fisch.canze.ui.cansee

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.Flow
import lu.fisch.canze.ui.components.CanzeCheckBox
import lu.fisch.canze.ui.components.CanzeEditText
import lu.fisch.canze.ui.components.CanzeRadioButton
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The CanSee dongle settings (was `CanSeeActivity`, opened from the settings). */
@Composable
fun CanSeeRoute(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: CanSeeViewModel = viewModel { CanSeeViewModel() }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CanSeeEffects(viewModel.effects, onClose)
    // a plain AppCompatActivity: back arrow, no menu
    SettingsScaffold(
        title = stringResource(Screen.CanSee.title),
        onBack = { viewModel.onIntent(CanSeeIntent.Back) },
        onCancel = null,
        modifier = modifier,
    ) {
        CanSeeScreen(state, viewModel::onIntent)
    }
}

/** Closes the screen once the settings are saved (both styles). */
@Composable
internal fun CanSeeEffects(effects: Flow<CanSeeEffect>, onClose: () -> Unit) {
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                CanSeeEffect.Close -> close()
            }
        }
    }
}

/**
 * `activity_can_see.xml` 1:1. The `ConstraintLayout` chains are placed by [CanSeeLayout]: the
 * headings 8dp from the start, the controls 32dp, each 8dp below the one above (the SSID field
 * 4dp, "Password" 32dp), the fields after their labels.
 */
@Composable
fun CanSeeScreen(state: CanSeeState, onIntent: (CanSeeIntent) -> Unit, modifier: Modifier = Modifier) {
    val heading = CanzeTheme.text.medium
    CanSeeLayout(modifier.fillMaxSize()) {
        ViewText("WiFi Mode", style = heading)
        WifiModes(state.wifiMode, onIntent)
        ViewText("WiFi Settings", style = heading)
        ViewText("SSID", style = heading)
        CanzeEditText(state.ssid, { onIntent(CanSeeIntent.EditSsid(it)) }, Modifier.width(CanzeTheme.dimens.canSeeSsidWidth))
        ViewText("Password", style = heading)
        CanzeEditText(
            state.password,
            { onIntent(CanSeeIntent.EditPassword(it)) },
            Modifier.width(CanzeTheme.dimens.editTextTenEms),
            password = true,
        )
        ViewText("Services", style = heading)
        CanzeCheckBox("LED's", state.leds, { onIntent(CanSeeIntent.SetLeds(it)) })
        CanzeCheckBox("Serial Debugging", state.serialDebugging, { onIntent(CanSeeIntent.SetSerialDebugging(it)) })
    }
}

/** The 201dp × 103dp radio group, its three buttons sharing the height. */
@Composable
private fun WifiModes(selected: CanSeeWifiMode, onIntent: (CanSeeIntent) -> Unit) {
    val dimens = CanzeTheme.dimens
    Column(Modifier.size(dimens.canSeeRadioGroupWidth, dimens.canSeeRadioGroupHeight).selectableGroup()) {
        for (mode in CanSeeWifiMode.entries) {
            CanzeRadioButton(
                mode.label,
                selected = mode == selected,
                onClick = { onIntent(CanSeeIntent.SelectWifiMode(mode)) },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

/**
 * Places the ten children of [CanSeeScreen] as the constraints of `activity_can_see.xml`:
 * WiFi Mode, radio group, WiFi Settings, SSID, SSID field, Password, password field, Services,
 * LED's, Serial Debugging.
 */
@Composable
private fun CanSeeLayout(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val spacing = CanzeTheme.spacing
    Layout(content, modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
        val p = measurables.map { it.measure(loose) }
        val start = spacing.screen.roundToPx()
        val indent = spacing.indent.roundToPx()
        val gap = spacing.screen.roundToPx()
        val xs = IntArray(p.size)
        val ys = IntArray(p.size)
        fun below(i: Int) = ys[i] + p[i].height

        fun place(i: Int, x: Int, y: Int) {
            xs[i] = x
            ys[i] = y
        }
        place(WIFI_MODE, start, gap)
        place(RADIO_GROUP, indent, below(WIFI_MODE) + gap)
        place(WIFI_SETTINGS, start, below(RADIO_GROUP) + gap)
        place(SSID, indent, below(WIFI_SETTINGS) + gap)
        place(SSID_FIELD, indent + p[SSID].width + spacing.fieldGapWide.roundToPx(), below(WIFI_SETTINGS) + spacing.small.roundToPx())
        place(PASSWORD, indent, below(SSID) + spacing.indent.roundToPx())
        place(PASSWORD_FIELD, indent + p[PASSWORD].width + spacing.fieldGap.roundToPx(), below(SSID_FIELD) + gap)
        place(SERVICES, start, below(PASSWORD_FIELD) + gap)
        place(LEDS, indent, below(SERVICES) + gap)
        place(SERIAL, indent, below(LEDS) + gap)
        layout(constraints.maxWidth, constraints.maxHeight) {
            p.forEachIndexed { i, placeable: Placeable -> placeable.place(xs[i], ys[i]) }
        }
    }
}

private const val WIFI_MODE = 0
private const val RADIO_GROUP = 1
private const val WIFI_SETTINGS = 2
private const val SSID = 3
private const val SSID_FIELD = 4
private const val PASSWORD = 5
private const val PASSWORD_FIELD = 6
private const val SERVICES = 7
private const val LEDS = 8
private const val SERIAL = 9

@PreviewAll
@Composable
private fun CanSeeScreenPreview() = CanzePreview(showWholeScreen = true) {
    CanSeeScreen(CanSeeState(ssid = "CanSee", leds = true), onIntent = {})
}
