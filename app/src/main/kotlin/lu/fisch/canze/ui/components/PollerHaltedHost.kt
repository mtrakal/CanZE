package lu.fisch.canze.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/** The activity of the Compose screens: it keeps the connection on pause while [pollerHalted]. */
interface PollerHaltedHost {
    var pollerHalted: Boolean
}

/**
 * For screens that stopped the poller for their own requests (`setDoRestartQueueOnResume(false)`
 * in the old activities): while this is composed, going to the background neither disconnects nor
 * reconnects (which would start the poller again).
 */
@Composable
fun KeepPollerHalted() {
    val host = LocalActivity.current as? PollerHaltedHost
    DisposableEffect(host) {
        host?.pollerHalted = true
        onDispose { host?.pollerHalted = false }
    }
}
