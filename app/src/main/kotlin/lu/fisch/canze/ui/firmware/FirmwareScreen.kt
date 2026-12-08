package lu.fisch.canze.ui.firmware

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.firmware.FirmwareKind
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.ui.components.CanzeButton
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.KeepPollerHalted
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The firmware screen (was `FirmwareActivity`) and the Twingo / Twizy test screens
 * (`TwingoTestActivity`, `TwizyTestActivity`): the same layout, [kind] selects the behaviour.
 */
@Composable
fun FirmwareRoute(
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
    ConnectionScaffold(screen.title, onBack, onBluetoothClick, modifier) {
        FirmwareScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/** Opens the links of the help text and shows "no view" messages (both styles). */
@Composable
internal fun FirmwareEffects(effects: Flow<FirmwareEffect>, messages: UserMessages) {
    val uriHandler by rememberUpdatedState(LocalUriHandler.current)
    val noViewFormat by rememberUpdatedState(stringResource(R.string.format_NoView))
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is FirmwareEffect.OpenUri -> uriHandler.openUri(effect.url)

                is FirmwareEffect.NoView -> {
                    val text = String.format(Locale.getDefault(), noViewFormat, "lEcu", effect.index.toString())
                    messages.show(UserMessage.Text(text, MessageLevel.ALWAYS))
                }
            }
        }
    }
}

/**
 * `activity_firmware.xml` 1:1: help text and "write all to csv" button, the ECU list (firmware
 * screen only), the four version lines, the debug line; the large spinner over it all while the
 * CSV is written.
 */
@Composable
fun FirmwareScreen(state: FirmwareState, onIntent: (FirmwareIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(CanzeTheme.spacing.screen),
        ) {
            HelpAndButtonRow(state, onIntent, Modifier.fillMaxWidth())
            EcuList(
                state,
                onIntent,
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            Column {
                state.versions.forEach { ViewText(it) }
                DebugLine(debugText)
            }
        }
        if (state.dumping) {
            CircularProgressIndicator(
                Modifier
                    .align(Alignment.Center)
                    .size(CanzeTheme.dimens.spinnerLarge),
                color = CanzeTheme.colors.accent,
            )
        }
    }
}

/** The help text (firmware screen only, an empty box on the test screens) and the CSV button. */
@Composable
private fun HelpAndButtonRow(state: FirmwareState, onIntent: (FirmwareIntent) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier) {
        HelpText(
            if (state.kind.listsEcus) stringResource(R.string.help_Ecus) else "",
            onLink = { onIntent(FirmwareIntent.OpenLink(it)) },
            Modifier
                .align(Alignment.CenterVertically)
                .weight(HELP_WEIGHT),
        )
        CanzeButton(
            stringResource(R.string.button_WriteCsv),
            onClick = { onIntent(FirmwareIntent.WriteAll) },
            // layout_marginTop / Bottom = -6dp: the button's inset reaches over the row
            Modifier
                .weight(BUTTON_WEIGHT)
                .negativeVerticalMargin(CanzeTheme.dimens.buttonInsetVertical),
            enabled = !state.dumping,
        )
    }
}

/** `lEcu0` … `lEcu28`: one line per ECU, the tapped one on a grey bar. */
@Composable
private fun EcuList(state: FirmwareState, onIntent: (FirmwareIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        state.ecus.forEachIndexed { index, label ->
            ViewText(
                label,
                Modifier
                    .padding(top = CanzeTheme.spacing.small)
                    .fillMaxWidth()
                    .then(if (state.selected == index) Modifier.background(CanzeTheme.colors.selection) else Modifier)
                    .clickable { onIntent(FirmwareIntent.SelectEcu(index)) },
            )
        }
    }
}

/** The `link` text: HTML with links, floating background, 5dp padding. */
@Composable
private fun HelpText(html: String, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = CanzeTheme.colors
    val link by rememberUpdatedState(onLink)
    val linkStyle = TextLinkStyles(SpanStyle(color = colors.accent, textDecoration = TextDecoration.Underline))
    val text = remember(html, linkStyle) {
        AnnotatedString.fromHtml(html, linkStyle) { annotation -> (annotation as? LinkAnnotation.Url)?.let { link(it.url) } }
    }
    Text(
        text,
        modifier
            .background(colors.floating)
            .padding(CanzeTheme.spacing.textPadding),
        color = colors.textSecondary,
        style = CanzeTheme.text.body,
    )
}

/** A negative `layout_marginTop` / `layout_marginBottom`: the content is [margin] taller than the space it takes. */
private fun Modifier.negativeVerticalMargin(margin: Dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx()
    val placeable = measurable.measure(constraints)
    val height = (placeable.height - 2 * extra).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.place(0, -extra) }
}

/** `layout_weight` of the help text and of the button. */
private const val HELP_WEIGHT = 0.7f
private const val BUTTON_WEIGHT = 0.3f

@PreviewAll
@Composable
private fun FirmwareScreenPreview() = CanzePreview {
    FirmwareScreen(
        state = FirmwareState(
            FirmwareKind.FIRMWARE,
            ecus = listOf("EVC (Electric Vehicle Controller EVC)", "LBC (Lithium Battery Controller)"),
            selected = 1,
            versions = listOf("LBC, diagVersion:0A", "LBC, supplier:CONTI", "LBC, soft:1234", "LBC, version:BEEF"),
        ),
        onIntent = {},
        debugText = "7bb.6180",
    )
}

@PreviewAll
@Composable
private fun FirmwareScreenDumpingPreview() = CanzePreview {
    FirmwareScreen(state = FirmwareState(FirmwareKind.TWIZY, dumping = true), onIntent = {}, debugText = "#Debug")
}
