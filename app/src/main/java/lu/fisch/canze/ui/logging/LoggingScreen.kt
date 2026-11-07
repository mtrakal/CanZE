package lu.fisch.canze.ui.logging

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.data.fieldlogging.LoggingLoggerRepository
import lu.fisch.canze.domain.fieldlogging.LoggableField
import lu.fisch.canze.domain.fieldlogging.LoggedField
import lu.fisch.canze.ui.components.CanzeButton
import lu.fisch.canze.ui.components.CanzeSpinner
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.WeightedRow
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The data logger settings (was `LoggingActivity`, opened from the settings). */
@Composable
fun LoggingRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoggingViewModel = viewModel { LoggingViewModel(LoggingLoggerRepository()) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // a plain AppCompatActivity without a label: the app name, no back arrow, no menu
    SettingsScaffold(stringResource(Screen.Logging.title), onBack = onClose, onCancel = null, modifier = modifier, showUp = false) {
        LoggingScreen(state, viewModel::onIntent)
    }
}

/** `activity_logging.xml` 1:1: field and interval spinners, "Add", the logged fields (`logger_field.xml` rows). */
@Composable
fun LoggingScreen(state: LoggingState, onIntent: (LoggingIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(CanzeTheme.spacing.screen)) {
        ViewText("Field")
        CanzeSpinner(state.fields.map { it.label }, state.fieldIndex, { onIntent(LoggingIntent.SelectField(it)) }, Modifier.fillMaxWidth())
        ViewText("Interval", Modifier.fillMaxWidth())
        CanzeSpinner(state.intervals.map(::intervalText), state.intervalIndex, { onIntent(LoggingIntent.SelectInterval(it)) }, Modifier.fillMaxWidth())
        CanzeButton("Add", { onIntent(LoggingIntent.Add) }, Modifier.fillMaxWidth())
        ViewText("Selected fields", Modifier.fillMaxWidth().padding(top = CanzeTheme.spacing.section))
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(state.logged) { index, logged ->
                if (index > 0) HorizontalDivider(thickness = CanzeTheme.dimens.listDivider, color = CanzeTheme.colors.divider)
                LoggedFieldRow(logged, onDelete = { onIntent(LoggingIntent.Delete(logged.field.sid)) })
            }
        }
    }
}

/** `logger_field.xml`: 40dp high, field 0.75, interval 0.15 (right aligned), Delete 0.1 of the space left. */
@Composable
private fun LoggedFieldRow(logged: LoggedField, onDelete: () -> Unit) {
    WeightedRow(ROW_WEIGHTS, Modifier.fillMaxWidth().height(CanzeTheme.dimens.loggerRowHeight)) {
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) { ViewText(logged.field.label) }
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
            ViewText(intervalText(logged.intervalSeconds), textAlign = TextAlign.End)
        }
        CanzeButton("Delete", onDelete, Modifier.fillMaxHeight())
    }
}

private fun intervalText(seconds: Int) = "$seconds s"

private val ROW_WEIGHTS = listOf(0.75f, 0.15f, 0.1f)

@PreviewAll
@Composable
private fun LoggingScreenPreview() = CanzePreview(showWholeScreen = true) {
    val speed = LoggableField("5d7.0", "5d7.0 : Speed [km/h]")
    LoggingScreen(
        LoggingState(fields = listOf(speed), logged = listOf(LoggedField(speed, 5))),
        onIntent = {},
    )
}
