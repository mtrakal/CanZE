# build-logic

Convention plugins of the CanZE build. They are an included build (`settings.gradle.kts`), and
`app/build.gradle.kts` applies them by id. The root `build.gradle.kts` puts the third-party plugins on
the classpath with `apply false`. Versions are only in `gradle/libs.versions.toml`.

| Plugin | What it sets up |
|---|---|
| `canze.android.application` | AGP and Kotlin, SDK levels (`canze.Android`), JDK 21, BuildConfig, ktlint and detekt with the Compose rules |
| `canze.android.compose` | Compose compiler, `buildFeatures.compose`, the Compose BOM, preview tooling |
| `canze.android.unit-test` | JUnit Platform (Kotest, MockK, JUnit 4 on the vintage engine), coroutines-test |
| `canze.android.screenshot-test` | Robolectric and Roborazzi |
| `canze.android.release` | Version name and code (`canze.AppVersion`), release signing, Gradle Play Publisher, Firebase when `google-services.json` is present |
| `canze.android.baseline-profile` | The app side of the baseline and startup profiles (`:benchmarks`): DEX layout optimisation, profileinstaller |
| `canze.android.benchmark` | The `:benchmarks` module: Macrobenchmark for `:app`, the managed device `pixel6Api34`, `-Pcanze.profileOnDevice` |
| `canze.kover` | Kover coverage with the shared filters |

Releases, the version code and signing are described in [docs/RELEASE.md](../docs/RELEASE.md).
