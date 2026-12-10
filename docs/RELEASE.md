# Releasing

A release is two files, both signed with the upload key:

- an **APK**, for GitHub and sideloading;
- an **App Bundle**, uploaded to Google Play with
  [Gradle Play Publisher](https://github.com/Triple-T/gradle-play-publisher), and to testers
  with Firebase App Distribution.

## Version

The version is set in code: `MAJOR`, `MINOR` and `PATCH` in
[`build-logic/.../canze/AppVersion.kt`](../build-logic/convention/src/main/kotlin/canze/AppVersion.kt).
The version name is `MAJOR.MINOR.PATCH`, for example `2.0.0`. Raise it there before a release;
`./gradlew -q :app:printVersionName` prints it.

The version code is `MAJOR MM PP BBB`:

- **MM:** 2 digits for the minor version.
- **PP:** 2 digits for the patch.
- **BBB:** 3 digits for the build number. Minor and patch must stay below 100.

The build number is taken from the first of these that is set:

1. `-Pcanze.buildNumber`
2. `GITHUB_RUN_NUMBER`, the workflow run on GitHub Actions
3. 0

It is taken modulo 1000, so it never spills into the patch digits.

Examples:

- `2.0.1` in run 1234 → 2 00 01 234 = `20001234`
- `2.1.0` locally → `20100000`

The largest possible code is 2147483647, so the major version can go up to 213.

Google Play needs a higher code for each upload. Every workflow run has a new run number, so a
second release of the same version gets a higher code. Only every 1000th run wraps around.

## Signing

- **Key:** the upload key is `release.keystore` in the repository root, alias `canze_upload_key`.
  It is git-ignored and must never be committed.
- **Locally:** put the passwords in `keystore.properties` in the repository root. It is git-ignored
  too.

  ```properties
  storePassword=...
  keyPassword=...
  # optional:
  # storeFile=release.keystore
  # keyAlias=canze_upload_key (or alias=)
  ```

- **On CI:** the same values come from the environment variables `CANZE_KEYSTORE_FILE`,
  `CANZE_KEYSTORE_PASSWORD`, `CANZE_KEY_ALIAS` and `CANZE_KEY_PASSWORD`.
- **Without a keystore and password:** the release build is unsigned. Debug builds are not
  affected.

## Building a release locally

```shell
./gradlew :app:assembleRelease :app:bundleRelease -Pcanze.buildNumber=1
```

Outputs:

- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/bundle/release/app-release.aab`

To upload the bundle to Google Play from your machine, put the service account key in
`play-service-account.json` in the repository root (git-ignored), then run:

```shell
./gradlew :app:publishReleaseBundle -Pcanze.buildNumber=1
```

The bundle goes to the **internal** track and is rolled out to the internal testers right away
(release status *completed*). Other tracks and statuses are set on the command line:

- `--track production` picks the track.
- `--release-status draft` leaves a draft to roll out in the Play Console (use it for production).

## R8 and the startup profiles

The release build runs R8 in full mode: it shrinks, optimises and obfuscates the code and shrinks
the resources (optimised resource shrinking, which needs `android.nonFinalResIds=true`). The keep
rules for the code that uses reflection are in `app/proguard-rules.pro`. Crash reports are readable
through the mapping file (`app/build/outputs/mapping/release/mapping.txt`), which the Crashlytics
plugin uploads and the release workflow attaches.

The baseline profile and the startup profile (DEX layout: the startup classes go to
`classes.dex`) come from the `:benchmarks` module. Generate them after bigger changes and commit the
result in `app/src/main/generated/baselineProfiles`:

```shell
./gradlew :app:generateBaselineProfile
```

This runs on a Gradle managed device (an AOSP Pixel 6 emulator, API 34, downloaded on the first
run). `-Pcanze.profileOnDevice` uses the connected phone instead. The startup benchmark compares
starts without and with the profile:

```shell
./gradlew :benchmarks:connectedBenchmarkReleaseAndroidTest
```

## Firebase

Crashlytics and Analytics are active only when `app/google-services.json` is present. Download it
from the Firebase console for the app `cz.mtrakal.canze`. The file is git-ignored. Without it the
Firebase plugins are not applied, and `Crashlytics` calls do nothing.

Debug builds never start Firebase, even with the file: `app/src/debug/AndroidManifest.xml` removes
its init provider, and Crashlytics collection is on only in release builds (the manifest placeholder
`crashlyticsCollectionEnabled`, set by `canze.android.release`).

### App Distribution

Release bundles go to testers through Firebase App Distribution. An App Bundle is distributed
through the Google Play app linked to the Firebase project (Play generates the APKs), so the app
must exist in Google Play and the link must be set up in the Firebase console.

- **Service account:** in Google Cloud for the Firebase project, create a service account with the
  role *Firebase App Distribution Admin* and a JSON key. Save it as `firebase-service-account.json`
  in the project root (git-ignored), or point `CANZE_FIREBASE_CREDENTIALS` at it. Without it
  `play-service-account.json` is used: the Firebase Admin SDK service account
  (`firebase-adminsdk-…`) of a project linked to Google Play can do both uploads.
- **Testers:** the group `testers` by default; change it with `-Pcanze.testerGroups=a,b`.
- **Upload:**

  ```shell
  ./gradlew :app:bundleRelease :app:appDistributionUploadRelease -Pcanze.releaseNotesFile=notes.txt
  ```

Until a release is rolled out in Google Play (a draft is not enough), the AAB upload fails with
"This app is not published in the Google Play console". Upload the APK instead:

```shell
./gradlew :app:assembleRelease :app:appDistributionUploadRelease -Pcanze.distributionArtifact=APK -Pcanze.releaseNotesFile=notes.txt
```

The task exists only when `app/google-services.json` is present.

## Releasing from GitHub

Raise the version in `AppVersion.kt` and push it first. Publishing a release on GitHub then runs
`.github/workflows/release.yml`. The tag must match the app version, for example `v2.0.1` or `2.0.1`
for 2.0.1, otherwise the workflow stops. The workflow:

1. checks the tag against the version;
2. runs the unit tests;
3. builds the signed APK and bundle;
4. uploads the bundle to Google Play (internal track, rolled out);
5. uploads the bundle to Firebase App Distribution (group `testers`), with the release
   description as release notes;
6. attaches `CanZE-<version>.apk`, `CanZE-<version>.aab` and the R8 mapping, if any, to
   the release.

You can also start the workflow by hand from the Actions tab. A manual run only builds: it keeps
the files as a workflow artifact and uploads nothing to Google Play.

### Repository secrets

Add these under Settings → Secrets and variables → Actions:

| Secret | Value |
|---|---|
| `CANZE_KEYSTORE_BASE64` | The keystore as base64. In PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.keystore"))` |
| `CANZE_KEYSTORE_PASSWORD` | The keystore password |
| `CANZE_KEY_PASSWORD` | The key password. Leave it out if it is the same as the keystore password. |
| `PLAY_SERVICE_ACCOUNT_JSON` | Optional: the content of the Google Play service account JSON key. Without it, the upload to Play is skipped. |
| `GOOGLE_SERVICES_JSON` | The content of `app/google-services.json` from the Firebase console. Without it the release is built without Crashlytics and Analytics. |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Optional: the content of the Firebase App Distribution service account JSON key. Without it `PLAY_SERVICE_ACCOUNT_JSON` is used; without both (or without `GOOGLE_SERVICES_JSON`), the upload to App Distribution is skipped. |

### Google Play, the first time

The privacy policy for the store listing (and the Data safety form) is `site/termsofuse.html`.
`.github/workflows/pages.yml` publishes `site/` to
[mtrakal.github.io/CanZE/termsofuse.html](https://mtrakal.github.io/CanZE/termsofuse.html) on a
push to `master` (Settings → Pages → Source: GitHub Actions). Update it when the app starts
collecting other data.

1. **App:** create the app with the application id `cz.mtrakal.canze` and turn on Play App
   Signing. `canze_upload_key` is then the upload key.
2. **First upload:** Google Play accepts API uploads only after the first bundle was uploaded by
   hand. Build it locally (above) and upload it in the Play Console.
3. **Service account:** in Google Cloud, create a service account with the Google Play Android
   Developer API enabled, and create a JSON key for it. In the Play Console under Users and
   permissions, invite the account and give it the release permissions for the app.
