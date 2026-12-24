package lu.fisch.canze.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** An AppCompat `RadioButton`: the 32dp button, the 14sp text right after it, centred vertically. */
@Composable
fun CanzeRadioButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompoundButtonBox { RadioButton(selected = selected, onClick = null) }
        CompoundButtonText(text)
    }
}

/** An AppCompat `CheckBox`: the 32dp box, the 14sp text right after it, centred vertically. */
@Composable
fun CanzeCheckBox(text: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompoundButtonBox { Checkbox(checked = checked, onCheckedChange = null) }
        CompoundButtonText(text)
    }
}

@Composable
private fun CompoundButtonBox(button: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Box(Modifier.size(CanzeTheme.dimens.compoundButton), contentAlignment = Alignment.Center) { button() }
    }
}

/** `Widget.CompoundButton`: default 14sp text in the primary text colour. */
@Composable
private fun CompoundButtonText(text: String) = Text(text, color = CanzeTheme.colors.onBackground, style = CanzeTheme.text.body)

/**
 * An AppCompat `EditText` (`abc_edit_text_material`): 18sp text over an underline in the control
 * colour, inset 4dp at the sides, 10dp at the top and 7dp at the bottom. [password] hides the text.
 */
@Composable
fun CanzeEditText(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, password: Boolean = false) {
    val colors = CanzeTheme.colors
    val dimens = CanzeTheme.dimens
    val underline = colors.textSecondary
    val state = rememberHoistedTextFieldState(value, onValueChange)
    val field = modifier
        .padding(
            start = dimens.editTextInsetHorizontal,
            end = dimens.editTextInsetHorizontal,
            top = dimens.editTextInsetTop,
            bottom = dimens.editTextInsetBottom,
        )
        .drawBehind {
            val y = size.height - dimens.editTextUnderline.toPx() / 2
            drawLine(underline, Offset(0f, y), Offset(size.width, y), dimens.editTextUnderline.toPx())
        }
        .padding(bottom = dimens.editTextPaddingBottom)
    val textStyle = CanzeTheme.text.medium.copy(color = colors.onBackground)
    val cursor = SolidColor(colors.accent)
    if (password) {
        BasicSecureTextField(state, field, textStyle = textStyle, cursorBrush = cursor)
    } else {
        BasicTextField(state, field, textStyle = textStyle, lineLimits = TextFieldLineLimits.SingleLine, cursorBrush = cursor)
    }
}

@PreviewAll
@Composable
private fun FormControlsPreview() = CanzePreview {
    Column {
        CanzeRadioButton("Off", selected = true, onClick = {})
        CanzeRadioButton("Client", selected = false, onClick = {})
        CanzeCheckBox("LED's", checked = true, onCheckedChange = {})
        CanzeEditText("CanSee", onValueChange = {}, Modifier.width(CanzeTheme.dimens.canSeeSsidWidth))
        CanzeEditText("secret", onValueChange = {}, password = true)
    }
}
