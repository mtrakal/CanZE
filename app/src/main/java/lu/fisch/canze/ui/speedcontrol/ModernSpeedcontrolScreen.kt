package lu.fisch.canze.ui.speedcontrol

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern average speed screen: the same [SpeedcontrolViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernSpeedcontrolRoute(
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
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Speedcontrol.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernSpeedcontrolScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/**
 * The average speed in a hero card (104 sp, the unit or "Tap anywhere to start" under it), the log
 * of measured speeds and the details in a card, the debug line. A tap anywhere (re)starts the
 * measurement, as on the classic screen.
 */
@Composable
fun ModernSpeedcontrolScreen(state: SpeedcontrolState, onIntent: (SpeedcontrolIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                onIntent(SpeedcontrolIntent.Start)
            }
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(ModernShapeTokens.hero)
                .background(scheme.primaryContainer)
                .padding(HERO_PADDING),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.label_averageSpeed), style = type.cardTitle, color = scheme.onPrimaryContainer)
            Text(state.speed, style = type.displaySpeed, color = scheme.onPrimaryContainer, maxLines = 1)
            Text(
                state.unit?.trim() ?: stringResource(R.string.label_TapToStart),
                style = type.body,
                color = scheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
            )
        }
        val details = when (val d = state.details) {
            is SpeedDetails.Text -> d.text
            is SpeedDetails.Message -> stringResource(d.id)
        }
        if (state.log.isNotEmpty() || details.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(ModernShapeTokens.card)
                    .background(scheme.surfaceContainer)
                    .padding(CARD_PADDING),
                verticalArrangement = Arrangement.spacedBy(GAP),
            ) {
                if (state.log.isNotEmpty()) {
                    Text(state.log, style = type.body, color = scheme.onSurface, maxLines = LOG_LINES)
                }
                if (details.isNotEmpty()) {
                    Text(details, style = type.label, color = scheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        DebugLine(debugText)
    }
}

/** `android:maxLines` of the classic log. */
private const val LOG_LINES = 5
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val HERO_PADDING = 24.dp
private val CARD_PADDING = 16.dp

@PreviewAll
@Composable
private fun ModernSpeedcontrolScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernSpeedcontrolScreen(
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
}
