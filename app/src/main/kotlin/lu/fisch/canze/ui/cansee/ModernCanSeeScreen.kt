package lu.fisch.canze.ui.cansee

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.components.rememberHoistedTextFieldState
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern CanSee settings: the same [CanSeeViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernCanSeeRoute(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: CanSeeViewModel = viewModel { CanSeeViewModel() }) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CanSeeEffects(viewModel.effects, onClose)
    val scheme = MaterialTheme.colorScheme
    SettingsScaffold(
        title = stringResource(Screen.CanSee.title),
        onBack = { viewModel.onIntent(CanSeeIntent.Back) },
        onCancel = null,
        modifier = modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernCanSeeScreen(state, viewModel::onIntent)
    }
}

/** Three cards: the WiFi mode (radio buttons), the WiFi settings (SSID and password) and the services (switches). */
@Composable
fun ModernCanSeeScreen(state: CanSeeState, onIntent: (CanSeeIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        SettingsCard("WiFi Mode") {
            Column(Modifier.selectableGroup()) {
                CanSeeWifiMode.entries.forEach { mode ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(mode == state.wifiMode, role = Role.RadioButton) { onIntent(CanSeeIntent.SelectWifiMode(mode)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == state.wifiMode, onClick = null, modifier = Modifier.padding(ROW_PADDING))
                        Text(mode.label, style = ModernTheme.type.body, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        SettingsCard("WiFi Settings") {
            OutlinedTextField(
                rememberHoistedTextFieldState(state.ssid) { onIntent(CanSeeIntent.EditSsid(it)) },
                Modifier.fillMaxWidth(),
                label = { Text("SSID") },
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            OutlinedSecureTextField(
                rememberHoistedTextFieldState(state.password) { onIntent(CanSeeIntent.EditPassword(it)) },
                Modifier.fillMaxWidth(),
                label = { Text("Password") },
            )
        }
        SettingsCard("Services") {
            SwitchRow("LED's", state.leds) { onIntent(CanSeeIntent.SetLeds(it)) }
            SwitchRow("Serial Debugging", state.serialDebugging) { onIntent(CanSeeIntent.SetSerialDebugging(it)) }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(scheme.surfaceContainer, ModernShapeTokens.card).padding(CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        Text(title, style = ModernTheme.type.cardTitle, color = scheme.primary)
        content()
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = ModernTheme.type.body, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = null)
    }
}

private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 16.dp
private val ROW_PADDING = 8.dp

@PreviewAll
@Composable
private fun ModernCanSeeScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernCanSeeScreen(CanSeeState(ssid = "CanSee", leds = true), onIntent = {})
    }
}
