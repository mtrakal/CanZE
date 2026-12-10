package lu.fisch.canze.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** A small capital heading over a group of rows. */
@Composable
internal fun GroupLabel(text: String) {
    Text(
        text,
        Modifier.padding(start = OnboardingDimens.groupLabelPadding, top = OnboardingDimens.cardGap),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A row to pick (a car, a dongle): picked on secondaryContainer, as the custom buttons' lists. */
@Composable
internal fun ChoiceRow(
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .clip(OnboardingDimens.row)
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainer)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = OnboardingDimens.rowHeight)
            .padding(horizontal = OnboardingDimens.cardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OnboardingDimens.cardPadding),
    ) {
        leading()
        Column(Modifier.weight(1f).padding(vertical = OnboardingDimens.textGap)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (selected) scheme.onSecondaryContainer else scheme.onSurface)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = scheme.primary)
    }
}

/** The round icon of a dongle row. */
@Composable
internal fun IconBadge(icon: Painter, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(OnboardingDimens.badge).clip(CircleShape).background(if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
    }
}

internal object OnboardingDimens {
    val screenPadding = 24.dp
    val sectionGap = 20.dp
    val cardGap = 10.dp
    val textGap = 4.dp
    val rowGap = 6.dp
    val cardPadding = 16.dp
    val chipPadding = 10.dp
    val chipIcon = 16.dp
    val groupLabelPadding = 8.dp
    val minTouch = 48.dp
    val rowHeight = 56.dp
    val badge = 40.dp
    val hero = 56.dp
    val logo = 64.dp
    val card = RoundedCornerShape(24.dp)
    val row = RoundedCornerShape(16.dp)
    val heroShape = RoundedCornerShape(18.dp)
    val logoShape = RoundedCornerShape(20.dp)
}

@PreviewAll
@Composable
private fun ChoiceRowPreview() = CanzePreview {
    ModernTheme {
        Column {
            GroupLabel("ZOE PHASE 1")
            ChoiceRow("ZOE R90 / R110", "ZE40", selected = true, onClick = {}, leading = { RadioButton(selected = true, onClick = null) })
            ChoiceRow("WiFi dongle", "192.168.0.10:35000", selected = false, onClick = {}, leading = {
                IconBadge(painterResource(R.drawable.ic_wifi), selected = false)
            })
        }
    }
}
