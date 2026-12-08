package lu.fisch.canze.ui.logging

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.data.fieldlogging.LoggingLoggerRepository
import lu.fisch.canze.domain.fieldlogging.LoggableField
import lu.fisch.canze.domain.fieldlogging.LoggedField
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.modern.ModernSelect
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern data logger settings: the same [LoggingViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernLoggingRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoggingViewModel = viewModel { LoggingViewModel(LoggingLoggerRepository()) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    SettingsScaffold(
        stringResource(Screen.Logging.title),
        onBack = onClose,
        onCancel = null,
        modifier = modifier,
        showUp = false,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernLoggingScreen(state, viewModel::onIntent)
    }
}

/** The field and interval dropdowns and "Add", then the logged fields in a card, each with its interval and "Delete". */
@Composable
fun ModernLoggingScreen(state: LoggingState, onIntent: (LoggingIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        val fields = state.fields.map { it.label }
        val intervals = state.intervals.map(::intervalText)
        ModernSelect("Field", fields, state.fieldIndex, { onIntent(LoggingIntent.SelectField(it)) }, Modifier.fillMaxWidth())
        ModernSelect("Interval", intervals, state.intervalIndex, { onIntent(LoggingIntent.SelectInterval(it)) }, Modifier.fillMaxWidth())
        FilledTonalButton({ onIntent(LoggingIntent.Add) }, Modifier.fillMaxWidth()) { Text("Add") }
        Text("Selected fields", Modifier.padding(top = GAP), style = ModernTheme.type.cardTitle, color = scheme.primary)
        LazyColumn(Modifier.fillMaxWidth().weight(1f).clip(ModernShapeTokens.card).background(scheme.surfaceContainer)) {
            items(state.logged, key = { it.field.sid }) { logged ->
                Row(Modifier.fillMaxWidth().padding(start = CARD_PADDING), verticalAlignment = Alignment.CenterVertically) {
                    Text(logged.field.label, Modifier.weight(1f), style = ModernTheme.type.body, color = scheme.onSurface)
                    Text(intervalText(logged.intervalSeconds), style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
                    TextButton({ onIntent(LoggingIntent.Delete(logged.field.sid)) }) { Text("Delete") }
                }
            }
        }
    }
}

private fun intervalText(seconds: Int) = "$seconds s"

private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp

@PreviewAll
@Composable
private fun ModernLoggingScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        val speed = LoggableField("5d7.0", "5d7.0 : Speed [km/h]")
        ModernLoggingScreen(LoggingState(fields = listOf(speed), logged = listOf(LoggedField(speed, 5))), onIntent = {})
    }
}
