package lu.fisch.canze.ui.elmtest

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.domain.elmtest.TestDongleUseCase
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.LogText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The dongle self test (was `ElmTestActivity`). */
@Composable
fun ElmTestRoute(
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
    ConnectionScaffold(Screen.ElmTest.title, onBack, onBluetoothClick, modifier) {
        ElmTestScreen(state)
    }
}

/** `activity_elm_test.xml` 1:1: a scrolling text with the screen padding. */
@Composable
fun ElmTestScreen(state: ElmTestState, modifier: Modifier = Modifier) {
    LogText(state.log, modifier.fillMaxSize().padding(CanzeTheme.spacing.screen))
}

@PreviewAll
@Composable
private fun ElmTestScreenPreview() = CanzePreview(showWholeScreen = true) {
    ElmTestScreen(ElmTestState("\nSending initialisation sequence\nReceived expected result\n==========\n"))
}
