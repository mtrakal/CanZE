package lu.fisch.canze.domain.news

/** The news line of the main menu; [isHtml] when it contains markup (links). */
data class News(val text: String, val isHtml: Boolean)

/** The project's news (`NEWS.json` on GitHub). */
interface NewsRepository {
    /** The news to show, null when there is none or the phone is offline. Fetched once per app run. */
    suspend fun latest(): News?
}
