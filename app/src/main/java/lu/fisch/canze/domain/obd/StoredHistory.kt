package lu.fisch.canze.domain.obd

/**
 * The values a field had: (wall clock time in ms, value), oldest first. The app keeps them for
 * about an hour (`CanzeDataSource`); the classic time plots start from them, so do the modern ones.
 */
fun interface StoredHistory {
    fun points(sid: String): List<Pair<Long, Double>>

    /** The stored points of each of [sids], read in one go (off the main thread). */
    fun of(sids: Collection<String>): Map<String, List<Pair<Long, Double>>> = sids.associateWith { points(it) }
}
