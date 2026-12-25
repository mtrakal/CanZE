package lu.fisch.canze.ui.elmtest

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.domain.elmtest.TestDongleUseCase
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.modern.LogCard
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern dongle self test: the same [ElmTestViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernElmTestRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ElmTestViewModel = viewModel {
        val container = CanZeApplication.container
        ElmTestViewModel(
            TestDongleUseCase(container.dongleTestPort, container.obdRepository, container.logger, container.dongleSpeedRecorder),
            AppStrings::getStringSingle,
            dispatchers = container.dispatchers,
            cleanupScope = container.backgroundScope,
        )
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.ElmTest.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernElmTestScreen(state)
    }
}

/** The test log in a card filling the screen. */
@Composable
fun ModernElmTestScreen(state: ElmTestState, modifier: Modifier = Modifier) {
    LogCard(state.log, modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL))
}

private val SCREEN_VERTICAL = 12.dp

@PreviewAll
@Composable
private fun ModernElmTestScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernElmTestScreen(ElmTestState("\nSending initialisation sequence\nReceived expected result\n==========\n"))
    }
}
