package lu.fisch.canze.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.ui.components.CanzeButton
import lu.fisch.canze.ui.components.SettingsScaffold
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** "Configure custom fragment" (was `SettingsCustomActivity`). */
@Composable
fun CustomButtonsRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    modern: Boolean = false,
    viewModel: CustomButtonsViewModel = viewModel {
        CustomButtonsViewModel(SettingsCustomButtonsStore(CanZeApplication.container.settingsRepository))
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                CustomButtonsEffect.Close -> close()
            }
        }
    }
    // the back gesture saved and re-applied the dark mode setting, the up arrow only saved
    BackHandler {
        viewModel.onIntent(CustomButtonsIntent.Done)
        CanZeApplication.container.darkModeHandler?.handleDarkMode()
    }
    val scheme = MaterialTheme.colorScheme
    SettingsScaffold(
        title = stringResource(Screen.SettingsCustom.title),
        onBack = { viewModel.onIntent(CustomButtonsIntent.Done) },
        onCancel = { viewModel.onIntent(CustomButtonsIntent.Cancel) },
        modifier = modifier,
        containerColor = if (modern) scheme.surface else CanzeTheme.colors.background,
        appBarColor = if (modern) scheme.surface else CanzeTheme.colors.appBar,
        onAppBarColor = if (modern) scheme.onSurface else CanzeTheme.colors.onAppBar,
    ) {
        if (modern) ModernCustomButtonsScreen(state, viewModel::onIntent) else CustomButtonsScreen(state, viewModel::onIntent)
    }
}

/** `activity_settings_custom.xml`: all screens, Add / Remove / Up / Down, the chosen screens. */
@Composable
fun CustomButtonsScreen(state: CustomButtonsState, onIntent: (CustomButtonsIntent) -> Unit, modifier: Modifier = Modifier) {
    val heading = CanzeTheme.text.medium.copy(fontWeight = FontWeight.Bold)
    Column(modifier.fillMaxSize()) {
        ViewText("All activities", Modifier.fillMaxWidth(), style = heading)
        ChoiceList(state.all, state.allPosition, { onIntent(CustomButtonsIntent.PickAll(it)) }, Modifier.weight(LIST_WEIGHT))
        Row(Modifier.fillMaxWidth()) {
            CanzeButton("Add", { onIntent(CustomButtonsIntent.Add) }, Modifier.weight(1f))
            CanzeButton("Remove", { onIntent(CustomButtonsIntent.Remove) }, Modifier.weight(1f))
            CanzeButton("Up", { onIntent(CustomButtonsIntent.Up) }, Modifier.weight(1f))
            CanzeButton("Down", { onIntent(CustomButtonsIntent.Down) }, Modifier.weight(1f))
        }
        ViewText("Selected activities", Modifier.fillMaxWidth(), style = heading)
        ChoiceList(state.selected, state.selectedHighlight, { onIntent(CustomButtonsIntent.PickSelected(it)) }, Modifier.weight(LIST_WEIGHT))
    }
}

/** `layout_weight="0.5"` of both lists. */
private const val LIST_WEIGHT = 0.5f

/** A single-choice `ListView` with `spinner_item` rows (grey, one line) and the button colour as selector. */
@Composable
private fun ChoiceList(items: List<String>, highlighted: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = CanzeTheme.colors
    LazyColumn(modifier.fillMaxWidth()) {
        itemsIndexed(items) { index, title ->
            ViewText(
                title,
                Modifier
                    .fillMaxWidth()
                    .then(if (index == highlighted) Modifier.background(colors.button) else Modifier)
                    .clickable { onPick(index) },
                color = colors.chart.grey,
                maxLines = 1,
            )
            // ?android:listDivider under every row
            HorizontalDivider(thickness = CanzeTheme.dimens.listDivider, color = colors.divider)
        }
    }
}

@PreviewAll
@Composable
private fun CustomButtonsScreenPreview() = CanzePreview(showWholeScreen = true) {
    CustomButtonsScreen(
        CustomButtonsState(
            all = listOf("CONSUMPTION", "CHARGING", "BATTERY", "DRIVING", "CLIMATE"),
            selected = listOf("BATTERY", "DRIVING"),
            allPosition = 2,
            selectedHighlight = 1,
        ),
        onIntent = {},
    )
}
