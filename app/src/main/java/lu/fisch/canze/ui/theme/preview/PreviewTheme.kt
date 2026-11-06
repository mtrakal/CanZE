package lu.fisch.canze.ui.theme.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.CanzeTheme

/**
 * Use for previewing composables with theme.
 */
@Composable
internal fun PreviewTheme(
    modifier: Modifier = Modifier,
    showBackground: Boolean = true,
    showWholeScreen: Boolean = false,
    content: @Composable () -> Unit,
) {
    CanzeTheme {
        Background(
            modifier = if (showWholeScreen) modifier.fillMaxSize() else modifier,
            color = if (showBackground) CanzeTheme.colors.background else Color.Unspecified,
        ) {
            content()
        }
    }
}


@Composable
internal fun Background(
    modifier: Modifier = Modifier,
    color: Color = CanzeTheme.colors.background,
    content: @Composable () -> Unit,
) {
    val tonalElevation = Dp.Unspecified

    Surface(
        modifier = modifier,
        color = if (color == Color.Unspecified) Color.Transparent else color,
        contentColor = CanzeTheme.colors.onBackground,
        tonalElevation = if (tonalElevation == Dp.Unspecified) 0.dp else tonalElevation,
    ) {
        content()
    }
}

@PreviewAll
@Composable
private fun PreviewThemePreview() {
    PreviewTheme {
        Text(text = "Hello CanZE!")
    }
}

@PreviewAll
@Composable
private fun NoBackgroundPreviewThemePreview() {
    PreviewTheme(showBackground = false) {
        Text(text = "Hello CanZE!")
    }
}

@PreviewAll
@Composable
private fun FullScreenPreviewThemePreview() {
    PreviewTheme(showWholeScreen = true) {
        Text(text = "Hello CanZE!")
    }
}

@PreviewAll
@Composable
private fun FullScreenNoBackgroundPreviewThemePreview() {
    PreviewTheme(showWholeScreen = true, showBackground = false) {
        Text(text = "Hello CanZE!")
    }
}
