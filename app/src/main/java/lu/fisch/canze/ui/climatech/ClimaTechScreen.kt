package lu.fisch.canze.ui.climatech

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.LegacyWidget
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.WidgetSpec

/** The climate screen (was `ClimaTechActivity`). */
@Composable
fun ClimaTechRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClimaTechViewModel = LocalContext.current.resources.let { resources ->
        viewModel {
            val container = CanZeApplication.container
            val car = container.currentCar()
            ClimaTechViewModel(container.observeClimaTech, car, ClimaStatusLists.load(resources, car))
        }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.ClimaTech.title, onBack, onBluetoothClick, modifier) {
        ClimaTechScreen(state, rememberDebugText())
    }
}

/**
 * `activity_climatech.xml` 1:1 (on a Spring `activity_climatech_spring.xml`): the value table
 * (on a Spring scrolling, as high as the temperature plot), the compressor plot (not on a Spring),
 * "Temperatures", the temperature plot filling the rest and the debug line.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun ClimaTechScreen(state: ClimaTechState, debugText: String, modifier: Modifier = Modifier, pollFields: Boolean = true) {
    val spacing = CanzeTheme.spacing
    val spring = state.car == Car.SPRING
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.screen),
    ) {
        if (spring) {
            ValueTable(
                state.rows,
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            )
        } else {
            ValueTable(state.rows, Modifier.fillMaxWidth())
            LegacyWidget(
                compressorPlotSpec(pollFields),
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.widget)
                    .height(CanzeTheme.dimens.smallPlotHeight),
            )
        }
        ViewText(
            stringResource(R.string.label_Temperatures),
            Modifier.padding(top = spacing.sectionLabel),
            style = CanzeTheme.text.body.copy(fontWeight = FontWeight.Bold),
        )
        LegacyWidget(
            temperaturePlotSpec(pollFields),
            Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        // the bottom margin is not part of the weighted height (the Spring table gets as much as the plot)
        Spacer(Modifier.height(spacing.widget))
        DebugLine(debugText)
    }
}

/** The `TableLayout`: label (70 %) and value at the end (30 %) per row. */
@Composable
private fun ValueTable(rows: List<ClimaRow>, modifier: Modifier = Modifier) {
    Column(modifier) {
        rows.forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = CanzeTheme.dimens.tableRowHeight),
            ) {
                ViewText(stringResource(row.label), Modifier.weight(LABEL_WEIGHT))
                ViewText(row.value, Modifier.weight(VALUE_WEIGHT), textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun compressorPlotSpec(pollFields: Boolean): WidgetSpec {
    val power = "764.6144.107"
    val state = "764.6143.86"
    return WidgetSpec(
        widget = "Timeplot", fieldSID = if (pollFields) "$power,$state" else null, text = stringResource(R.string.label_IH_ClimCompPWRStatus),
        axisMinY = "0", axisMaxY = "7000", majorTicks = "1000", minorTicks = "500",
        colorRanges = "[{'sid':'$power','color':'#008a1d','from':0,'to':1500},{'sid':'$power','color':'#ffaa17','from':1500,'to':3000}," +
            "{'sid':'$power','color':'#FF0000','from':3000,'to':4500},{'sid':'$power','color':'#cc00ff','from':4500,'to':6000}," +
            "{'sid':'$state','color':'#008a1d','from':1,'to':1},{'sid':'$state','color':'#ffffff','from':2,'to':2}]",
        intervals = "{}", options = "{'$power':'gradient','$state':'colorline[6800],dot'}",
        backgroundColor = BACKGROUND, foregroundColor = FOREGROUND,
    )
}

@Composable
private fun temperaturePlotSpec(pollFields: Boolean): WidgetSpec {
    val external = "764.6143.110"
    val internal = "764.6121.26"
    val setpoint = "800.6105.24"
    val battery = "42e.44"
    return WidgetSpec(
        widget = "Timeplot", fieldSID = if (pollFields) "$external,$internal,$setpoint,$battery" else null,
        text = stringResource(R.string.graph_Climatech),
        axisMinY = "-10", axisMaxY = "40", majorTicks = "10", minorTicks = "2",
        colorRanges = "[{'sid':'$battery','color':'#808080','from':-100,'to':100},{'sid':'$internal','color':'$FOREGROUND','from':-40,'to':100}]",
        intervals = "{'$external':10000,'$internal':10000,'$setpoint':2000,'$battery':10000}",
        backgroundColor = BACKGROUND, foregroundColor = FOREGROUND,
    )
}

private const val FOREGROUND = "?android:attr/colorForeground"
private const val BACKGROUND = "?android:attr/colorBackground"

/** `layout_weight` of the label and value columns. */
private const val LABEL_WEIGHT = 0.7f
private const val VALUE_WEIGHT = 0.3f

@PreviewAll
@Composable
private fun ClimaTechScreenPreview() = CanzePreview {
    ClimaTechScreen(ClimaTechState(Car.ZOE_R90), debugText = "#Debug", pollFields = false)
}

@PreviewAll
@Composable
private fun ClimaTechScreenSpringPreview() = CanzePreview {
    ClimaTechScreen(ClimaTechState(Car.SPRING), debugText = "#Debug", pollFields = false)
}
