package canze

/**
 * The app version, see docs/RELEASE.md. Raise [MAJOR], [MINOR] or [PATCH] here for a new release;
 * the GitHub release tag must match [NAME] (`v2.0.0` or `2.0.0`).
 *
 * The version code is `MAJOR MM PP BBB`: 2 digits for the minor version, 2 for the patch and 3 for the
 * build number, taken modulo 1000 so it never reaches the patch: 2.0.1 in build 1234 -> 20001234.
 */
object AppVersion {
    const val MAJOR = 2
    const val MINOR = 0
    const val PATCH = 10

    const val NAME = "$MAJOR.$MINOR.$PATCH"

    init {
        // Int.MAX_VALUE = 2147483647
        require(MAJOR in 0..213) { "MAJOR must be 0..213" }
        require(MINOR in 0..99) { "MINOR must be 0..99" }
        require(PATCH in 0..99) { "PATCH must be 0..99" }
    }

    fun code(buildNumber: Int): Int = MAJOR * 10_000_000 + MINOR * 100_000 + PATCH * 1_000 + buildNumber % 1000
}
