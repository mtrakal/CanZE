package lu.fisch.canze.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * An `EditText` with a plain colour background (no underline, no padding: a `ColorDrawable`
 * background replaces the theme's): `android:digits` ([allowedChars], null for any),
 * `android:maxLength` ([maxLength]), `textCapCharacters` ([capitalizeCharacters]). Text 18sp
 * (`?textAppearanceMediumInverse`), primary colour, the disabled colour when not [enabled].
 */
@Composable
fun CanzeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    background: Color = CanzeTheme.colors.button,
    textAlign: TextAlign = TextAlign.Start,
    allowedChars: String? = null,
    maxLength: Int = Int.MAX_VALUE,
    capitalizeCharacters: Boolean = false,
    style: TextStyle = CanzeTheme.text.medium,
) {
    val colors = CanzeTheme.colors
    BasicTextField(
        state = rememberHoistedTextFieldState(value, onValueChange),
        modifier = modifier.background(background),
        enabled = enabled,
        inputTransformation = remember(allowedChars, maxLength) { AllowedChars(allowedChars, maxLength) },
        textStyle = style.copy(color = if (enabled) colors.onBackground else colors.textDisabled, textAlign = textAlign),
        keyboardOptions = KeyboardOptions(
            capitalization = if (capitalizeCharacters) KeyboardCapitalization.Characters else KeyboardCapitalization.Unspecified,
        ),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.accent),
    )
}

/** `android:digits` ([allowed], null for any) and `android:maxLength`: what is typed is filtered, then cut. */
private class AllowedChars(private val allowed: String?, private val maxLength: Int) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence().toString()
        val kept = (if (allowed == null) typed else typed.filter { it in allowed }).take(maxLength)
        if (kept != typed) replace(0, length, kept)
    }
}

@PreviewAll
@Composable
private fun CanzeTextFieldPreview() = CanzePreview {
    Column {
        CanzeTextField("8A1B2C", {}, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        CanzeTextField("000000", {}, Modifier.fillMaxWidth(), enabled = false, textAlign = TextAlign.Center)
    }
}
