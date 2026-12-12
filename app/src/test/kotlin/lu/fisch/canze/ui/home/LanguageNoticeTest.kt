package lu.fisch.canze.ui.home

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import java.util.Locale
import lu.fisch.canze.ui.theme.preview.CanzePreview
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Russian is not supported: the notice shows on a Russian phone only. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LanguageNoticeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = "ru")
    fun russian() {
        compose.setContent { CanzePreview { LanguageNotice() } }

        compose.onNodeWithText("Glory to Ukraine", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "uk")
    fun ukrainian() {
        compose.setContent { CanzePreview { LanguageNotice() } }

        compose.onNodeWithText("Glory to Ukraine", substring = true).assertDoesNotExist()
    }

    @Test
    fun languages() {
        assertEquals(true, unsupportedLanguage(Locale.forLanguageTag("ru-RU")))
        assertEquals(false, unsupportedLanguage(Locale.forLanguageTag("uk-UA")))
        assertEquals(false, unsupportedLanguage(Locale.forLanguageTag("cs")))
    }
}
