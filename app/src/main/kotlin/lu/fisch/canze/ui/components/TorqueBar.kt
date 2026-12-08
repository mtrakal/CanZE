package lu.fisch.canze.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The wheel torque bar of the Dash and Consumption screens (the `bar_torque` `RelativeLayout`):
 * braking torque growing to the left in the first third with the thin "maximum braking torque"
 * bar under it, accelerating torque in the other two thirds, "Wheel torque" over the start and
 * [torqueText] (20sp bold) over the end. 8dp margin at the top and the sides.
 */
@Composable
fun TorqueBar(
    brakeTorque: Int,
    maxBrakeTorque: Int,
    accelTorque: Int,
    torqueText: String,
    modifier: Modifier = Modifier,
    brakeTorqueMax: Int = BRAKE_TORQUE_MAX,
    accelTorqueMax: Int = ACCEL_TORQUE_MAX,
) {
    val spacing = CanzeTheme.spacing
    val dimens = CanzeTheme.dimens
    Box(modifier.fillMaxWidth().padding(start = spacing.widget, top = spacing.widget, end = spacing.widget)) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                CanzeProgressBar(brakeTorque, brakeTorqueMax, BarStyle.DECEL)
                // layout_height 9dp with paddingTop 2dp
                CanzeProgressBar(
                    maxBrakeTorque,
                    brakeTorqueMax,
                    BarStyle.DECEL_AIM,
                    Modifier.padding(top = spacing.tiny),
                    height = dimens.progressBarThinHeight - spacing.tiny,
                )
            }
            CanzeProgressBar(accelTorque, accelTorqueMax, BarStyle.ACCEL, Modifier.weight(2f))
        }
        ViewText(
            stringResource(R.string.label_WheelTorque),
            Modifier.padding(start = spacing.small).height(dimens.progressBarHeight),
        )
        ViewText(
            torqueText,
            Modifier.align(Alignment.TopEnd).padding(end = spacing.small),
            style = CanzeTheme.text.large.copy(fontWeight = FontWeight.Bold),
        )
    }
}

/** `android:max` of the braking torque bars. */
const val BRAKE_TORQUE_MAX = 1536

/** `android:max` of the accelerating torque bar. */
const val ACCEL_TORQUE_MAX = 2048

@PreviewAll
@Composable
private fun TorqueBarPreview() = CanzePreview {
    TorqueBar(brakeTorque = PREVIEW_BRAKE, maxBrakeTorque = PREVIEW_MAX_BRAKE, accelTorque = PREVIEW_ACCEL, torqueText = "120 Nm")
}

private const val PREVIEW_BRAKE = 400
private const val PREVIEW_MAX_BRAKE = 900
private const val PREVIEW_ACCEL = 1200
