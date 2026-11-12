package lu.fisch.canze.ui.firmware

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.firmware.FirmwareKind
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.KeepPollerHalted
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern firmware and Twingo / Twizy test screens: the same [FirmwareViewModel] as the classic ones, inside [ModernTheme]. */
@Composable
fun ModernFirmwareRoute(
    screen: Screen,
    kind: FirmwareKind,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    messages: UserMessages = CanZeApplication.container.messages,
    viewModel: FirmwareViewModel = viewModel(key = kind.name) {
        val container = CanZeApplication.container
        FirmwareViewModel(container.firmwareUseCase(), kind, container.backgroundScope, container.io)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FirmwareEffects(viewModel.effects, messages)
    if (kind.keepsPollerHalted) KeepPollerHalted()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        screen.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernFirmwareScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/**
 * The help text (firmware screen only) and the "write all to CSV" button, the ECU list in a card
 * (the tapped one on secondaryContainer), the four version lines in monospace and the debug line;
 * a progress indicator over it all while the CSV is written.
 */
@Composable
fun ModernFirmwareScreen(state: FirmwareState, onIntent: (FirmwareIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            if (state.kind.listsEcus) HelpCard(stringResource(R.string.help_Ecus)) { onIntent(FirmwareIntent.OpenLink(it)) }
            FilledTonalButton({ onIntent(FirmwareIntent.WriteAll) }, Modifier.fillMaxWidth(), enabled = !state.dumping) {
                Text(stringResource(R.string.button_WriteCsv), maxLines = 1)
            }
            EcuList(state, onIntent, Modifier.fillMaxWidth().weight(1f))
            Text(
                state.versions.joinToString("\n"),
                Modifier.fillMaxWidth().clip(ModernShapeTokens.card).background(scheme.surfaceContainer).padding(CARD_PADDING),
                style = ModernTheme.type.label.copy(fontFamily = FontFamily.Monospace),
                color = scheme.onSurface,
                minLines = state.versions.size,
            )
            DebugLine(debugText)
        }
        if (state.dumping) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }
}

/** The help text with its links in the primary colour. */
@Composable
private fun HelpCard(html: String, onLink: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val link by rememberUpdatedState(onLink)
    val linkStyle = TextLinkStyles(SpanStyle(color = scheme.primary, textDecoration = TextDecoration.Underline))
    val text = remember(html, linkStyle) {
        AnnotatedString.fromHtml(html, linkStyle) { annotation -> (annotation as? LinkAnnotation.Url)?.let { link(it.url) } }
    }
    Text(
        text,
        Modifier.fillMaxWidth().clip(ModernShapeTokens.card).background(scheme.surfaceContainer).padding(CARD_PADDING),
        style = ModernTheme.type.body,
        color = scheme.onSurfaceVariant,
    )
}

/** One line per ECU in a scrolling card; the tapped one is highlighted. */
@Composable
private fun EcuList(state: FirmwareState, onIntent: (FirmwareIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.clip(ModernShapeTokens.card).background(scheme.surfaceContainer).verticalScroll(rememberScrollState())) {
        state.ecus.forEachIndexed { index, label ->
            val selected = state.selected == index
            Text(
                label,
                Modifier
                    .fillMaxWidth()
                    .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainer)
                    .clickable(role = Role.Button) { onIntent(FirmwareIntent.SelectEcu(index)) }
                    .padding(horizontal = CARD_PADDING, vertical = ROW_PADDING),
                style = ModernTheme.type.body,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp
private val ROW_PADDING = 10.dp

@PreviewAll
@Composable
private fun ModernFirmwareScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernFirmwareScreen(
            FirmwareState(
                FirmwareKind.FIRMWARE,
                ecus = listOf("EVC (Electric Vehicle Controller EVC)", "LBC (Lithium Battery Controller)"),
                selected = 1,
                versions = listOf("LBC, diagVersion:0A", "LBC, supplier:CONTI", "LBC, soft:1234", "LBC, version:BEEF"),
            ),
            onIntent = {},
            debugText = "7bb.6180",
        )
    }
}
