package lu.fisch.canze.data.news

import com.google.gson.JsonParser
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.domain.news.News
import lu.fisch.canze.domain.news.NewsRepository

/**
 * `NEWS.json` from the CanZE repository, as `MainFragment.getNews`: `{"version": n, "news": "…"}`,
 * a newer [versionCode] than the app's adds an upgrade hint; failures (offline) mean no news.
 * The answer is kept for the rest of the app run (the fragment fetched it once).
 */
class GithubNewsRepository(
    private val versionCode: Int = BuildConfig.VERSION_CODE,
    private val download: () -> String? = ::downloadNews,
) : NewsRepository {
    private val mutex = Mutex()
    private var fetched = false
    private var news: News? = null

    override suspend fun latest(): News? = mutex.withLock {
        if (!fetched) {
            news = withContext(Dispatchers.IO) { parse(download()) }
            fetched = true
        }
        news
    }

    internal fun parse(json: String?): News? {
        if (json == null) return null
        return try {
            val root = JsonParser.parseString(json).asJsonObject
            val version = root.get("version").asInt
            var text = root.get("news").asString
            val isHtml = text.contains("<")
            if (version > versionCode) {
                text = if (isHtml) "<p>Please upgrade CanZE</p>$text" else "Please upgrade CanZE\n\n$text"
            }
            if (text.isEmpty()) null else News(text, isHtml)
        } catch (e: Exception) {
            null // malformed: no news, as before
        }
    }

    companion object {
        private const val NEWS_URL = "https://raw.githubusercontent.com/fesch/CanZE/Development/NEWS.json"

        private fun downloadNews(): String? = try {
            val connection = URL(NEWS_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                    buildString { reader.lineSequence().forEach { append(it) } }
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            null // offline
        }
    }
}
