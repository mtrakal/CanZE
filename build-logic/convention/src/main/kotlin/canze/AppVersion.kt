package canze

/**
 * The app version, see docs/RELEASE.md.
 *
 * The name comes from `-Pcanze.versionName` (a GitHub release passes its tag, a leading `v` is
 * dropped). The code is `MAJOR MM PP BBB`: 2 digits for the minor version, 2 for the patch and 3 for
 * the build number, which is taken modulo 1000 so it never reaches the patch. A suffix such as
 * `-beta1` is ignored for the code: 2.0.1 in build 1234 -> 2 00 01 234 = 20001234.
 */
data class AppVersion(val name: String, val code: Int) {
    companion object {
        const val DEFAULT_NAME = "2.0.0"

        fun of(versionName: String?, buildNumber: String?): AppVersion {
            val name = (versionName ?: DEFAULT_NAME).removePrefix("v")
            val parts = name.substringBefore('-').split('.').map {
                requireNotNull(it.toIntOrNull()) { "Version must be MAJOR.MINOR.PATCH: $name" }
            }
            require(parts.size in 1..3) { "Version must be MAJOR.MINOR.PATCH: $name" }
            val (major, minor, patch) = parts + List(3 - parts.size) { 0 }
            require(minor < 100 && patch < 100) { "Minor and patch must be below 100: $name" }
            require(major <= MAX_MAJOR) { "Major must be at most $MAX_MAJOR: $name" }
            val build = (buildNumber?.toIntOrNull() ?: 0) % 1000
            return AppVersion(name, major * 10_000_000 + minor * 100_000 + patch * 1_000 + build)
        }

        /** Int.MAX_VALUE = 2147483647 */
        private const val MAX_MAJOR = 213
    }
}
