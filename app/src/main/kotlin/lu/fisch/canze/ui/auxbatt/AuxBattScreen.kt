package lu.fisch.canze.ui.auxbatt

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.auxbatt.ObserveAuxBattUseCase.Companion.VEHICLE_STATE
import lu.fisch.canze.domain.auxbatt.ObserveAuxBattUseCase.Companion.VOLTAGE
import lu.fisch.canze.ui.components.CanzeWidget
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.LabelValueRow
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.WidgetSpec

/** The 12 V battery screen (was `AuxBattTechActivity`). */
@Composable
fun AuxBattTechRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuxBattViewModel = LocalResources.current.let { resources ->
        viewModel {
            val container = CanZeApplication.container
            AuxBattViewModel(container.observeAuxBatt, AuxBattStatusLists.load(resources, container.currentCar()), dispatchers = container.dispatchers)
        }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.AuxBattTech.title, onBack, onBluetoothClick, modifier) {
        AuxBattScreen(state, rememberDebugText())
    }
}

/**
 * `activity_auxbatt.xml` 1:1: the value table, the voltage / vehicle state time plot (8dp more
 * margin at the sides and the top) and the debug line.
 *
 * [pollFields] false draws the widget without registering its fields (screenshot tests).
 */
@Composable
fun AuxBattScreen(state: AuxBattState, debugText: String, modifier: Modifier = Modifier, pollFields: Boolean = true) {
    val spacing = CanzeTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.screen),
    ) {
        LabelValueRow(stringResource(R.string.label_12V), state.voltage)
        LabelValueRow(stringResource(R.string.label_12A), state.current)
        LabelValueRow(stringResource(R.string.label_DcLoad), state.dcDcLoad)
        LabelValueRow(stringResource(R.string.label_vehiclestate), state.vehicleState)
        LabelValueRow(stringResource(R.string.label_VoltageLoad), state.voltageUnderLoad)
        LabelValueRow(stringResource(R.string.label_CurrentLoad), state.currentUnderLoad)
        LabelValueRow(stringResource(R.string.label_AuxStatus), state.auxStatus)
        VoltagePlot(
            pollFields,
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = spacing.widget, top = spacing.widget, end = spacing.widget),
        )
        DebugLine(debugText)
    }
}

/** 12 V voltage (coloured by level) and the vehicle state as a coloured line. */
@Composable
private fun VoltagePlot(pollFields: Boolean, modifier: Modifier = Modifier) {
    val states = listOf("#ff0000", "#00ff00", "#0000ff", "#ffff00", "#00ffff", "#ff00ff", "#000000", "#808080")
        .mapIndexed { value, color -> "{'sid':'$VEHICLE_STATE','color':'$color','from':$value,'to':$value}" }
    CanzeWidget(
        WidgetSpec(
            widget = "Timeplot", fieldSID = if (pollFields) "$VOLTAGE,$VEHICLE_STATE" else null, text = stringResource(R.string.graph_VoltageState),
            axisMinY = "9", axisMaxY = "15", majorTicks = "1", minorTicks = "1",
            colorRanges = (
                listOf(
                    "{'sid':'$VOLTAGE','color':'#5050ff','from':9,'to':12}",
                    "{'sid':'$VOLTAGE','color':'#50ff50','from':12,'to':14}",
                    "{'sid':'$VOLTAGE','color':'#ff5050','from':14,'to':15}",
                ) + states
                ).joinToString(",", "[", "]"),
            options = "{'$VOLTAGE':'gradient','$VEHICLE_STATE':'colorline[14.8],dot'}",
            timeScale = TIME_SCALE,
            backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
        ),
        modifier,
    )
}

/** `custom:timeScale` of the plot. */
private const val TIME_SCALE = 4

@PreviewAll
@Composable
private fun AuxBattScreenPreview() = CanzePreview {
    AuxBattScreen(AuxBattState(voltage = "12.6", current = "3.1", vehicleState = "Driving"), debugText = "#Debug", pollFields = false)
}
