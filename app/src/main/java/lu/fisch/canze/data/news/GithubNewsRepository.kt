package lu.fisch.canze.data.news

import com.google.gson.JsonParser
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineDispatcher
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
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : NewsRepository {
    private val mutex = Mutex()
    private var fetched = false
    private var news: News? = null

    override suspend fun latest(): News? = mutex.withLock {
        if (!fetched) {
            news = withContext(io) { parse(download()) }
            fetched = true
        }
        news
    }

    // as MainFragment.getNews: a malformed file means no news
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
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
        private const val TIMEOUT_MS = 10_000

        // as MainFragment.getNews: any failure (offline) means no news
        @Suppress("TooGenericExceptionCaught", "SwallowedException")
        private fun downloadNews(): String? = try {
            val connection = URL(NEWS_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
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
