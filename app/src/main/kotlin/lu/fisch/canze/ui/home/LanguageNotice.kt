package lu.fisch.canze.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** True for the languages CanZE has no translation for on purpose (Russian, see [LanguageNotice]). */
fun unsupportedLanguage(locale: Locale): Boolean = locale.language == "ru"

/**
 * Russian is not supported because Russia started the war against Ukraine: on a Russian phone
 * the app is in English and the home screen says why. Shows nothing for other languages.
 */
@Composable
fun LanguageNotice(modifier: Modifier = Modifier, locale: Locale = LocalConfiguration.current.locales[0]) {
    if (!unsupportedLanguage(locale)) return
    val scheme = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.language_ru_unsupported),
        modifier.fillMaxWidth().background(scheme.errorContainer).padding(horizontal = 16.dp, vertical = 8.dp),
        color = scheme.onErrorContainer,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@PreviewAll
@Composable
private fun LanguageNoticePreview() = CanzePreview {
    LanguageNotice(locale = Locale.forLanguageTag("ru"))
}
