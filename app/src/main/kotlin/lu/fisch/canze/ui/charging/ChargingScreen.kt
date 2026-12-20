package lu.fisch.canze.ui.charging

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ButtonShades
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.TableCell
import lu.fisch.canze.ui.components.TableRowSpec
import lu.fisch.canze.ui.components.ViewTable
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.labelValueRow
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The charging screen (was `ChargingActivity`). */
@Composable
fun ChargingRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingViewModel =
        viewModel { ChargingViewModel(CanZeApplication.container.observeCharging, dispatchers = CanZeApplication.container.dispatchers) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Charging.title, onBack, onBluetoothClick, modifier) {
        ChargingScreen(state, rememberDebugText())
    }
}

/**
 * `activity_charging.xml` 1:1: available charging power and max charge side by side, DC power and
 * range centred (48sp values in grey boxes), state of charge, health and temperature below, the
 * debug line.
 */
@Composable
fun ChargingScreen(state: ChargingState, debugText: String, modifier: Modifier = Modifier) {
    val space = stringResource(R.string.default_DoubleSpace)
    Column(
        modifier
            .fillMaxSize()
            .padding(CanzeTheme.spacing.screen),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            PowerTable(state)
            // the 0dp/weight spacer TextView, one line high inside the ScrollView
            ViewText(space, Modifier.fillMaxWidth())
            CentredTable(state)
            val rowGap = CanzeTheme.spacing.large
            ViewTable(
                listOf(
                    labelValueRow(stringResource(R.string.label_UserSOC), state.userSoc).copy(marginTop = rowGap),
                    labelValueRow(stringResource(R.string.label_RealSOC), state.realSoc),
                    labelValueRow(stringResource(R.string.label_SOH), state.stateOfHealth),
                    labelValueRow(stringResource(R.string.label_HvTemp), state.hvTemperature),
                ),
            )
        }
        DebugLine(debugText)
    }
}

/** Available charging power and max charge (weights 5 : 1 : 5 with a 20dp gap column). */
@Composable
private fun PowerTable(state: ChargingState) {
    val base = CanzeTheme.colors.button
    val space = stringResource(R.string.default_DoubleSpace)
    val maxChargeBackground = if (state.maxChargeAlarm) Color(ButtonShades.alarm(base.toArgb())) else base
    ViewTable(
        listOf(
            TableRowSpec(
                listOf(
                    boxCell(stringResource(R.string.label_AvChPwr), base, BOX_WEIGHT),
                    TableCell("", weight = 1f, width = CanzeTheme.spacing.large),
                    boxCell(stringResource(R.string.label_max_charge), base, BOX_WEIGHT),
                ),
            ),
            TableRowSpec(
                listOf(
                    valueCell(state.availableChargingPower, base, BOX_WEIGHT),
                    TableCell(space, weight = 1f),
                    valueCell(state.maxCharge, maxChargeBackground, BOX_WEIGHT),
                ),
            ),
        ),
    )
}

/** DC power and range in the middle third. */
@Composable
private fun CentredTable(state: ChargingState) {
    val base = CanzeTheme.colors.button
    val space = TableCell(stringResource(R.string.default_DoubleSpace), weight = 1f)
    fun row(middle: TableCell) = TableRowSpec(listOf(space, middle, space))
    ViewTable(
        listOf(
            row(boxCell(stringResource(R.string.label_DcPwr), base, 1f)),
            row(valueCell(state.dcPower, base, 1f)),
            row(boxCell(stringResource(R.string.label_DISTA), base, 1f)).copy(marginTop = CanzeTheme.spacing.large),
            row(valueCell(state.range, base, 1f)),
        ),
    )
}

/** A centred 14sp label on the button colour. */
private fun boxCell(text: String, background: Color, weight: Float) = TableCell(text, weight = weight, gravity = Alignment.TopCenter, background = background)

/** A centred 48sp value on [background]. */
@Composable
private fun valueCell(text: String, background: Color, weight: Float) =
    TableCell(text, weight = weight, gravity = Alignment.TopCenter, style = CanzeTheme.text.valueHuge, background = background)

/** `layout_weight` of the two boxes of the first table (the gap column has 1). */
private const val BOX_WEIGHT = 5f

@PreviewAll
@Composable
private fun ChargingScreenPreview() = CanzePreview {
    ChargingScreen(
        state = ChargingState(
            availableChargingPower = "22.0",
            maxCharge = "11.5",
            maxChargeAlarm = true,
            dcPower = "11.2",
            range = "180",
            userSoc = "54.0",
            realSoc = "56.5",
            stateOfHealth = "96.0",
            hvTemperature = "18.0",
        ),
        debugText = "#Debug",
    )
}
