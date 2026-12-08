package lu.fisch.canze.ui.theme.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Utility function to show composable [androidx.compose.ui.tooling.preview.Preview] with [lu.fisch.canze.ui.theme.CanzeTheme] applied.
 *
 * Do not use in production layouts.
 */
@Composable
fun CanzePreview(
    modifier: Modifier = Modifier,
    showWholeScreen: Boolean = false,
    content: @Composable () -> Unit,
) {
    PreviewTheme(showWholeScreen = showWholeScreen, modifier = modifier) {
        content()
    }
}

@PreviewAll
@Composable
private fun CanzePreviewPreview() {
    CanzePreview(showWholeScreen = true) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = "Hello CanZE!")
        }
    }
}

@PreviewAll
@Composable
private fun CanzePreviewNotWholeScreenPreview() {
    CanzePreview(showWholeScreen = false) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = "Hello CanZE!")
        }
    }
}
