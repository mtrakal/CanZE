# Releasing

A release is two files, both signed with the upload key:

- an **APK**, for GitHub and sideloading;
- an **App Bundle**, uploaded to Google Play with
  [Gradle Play Publisher](https://github.com/Triple-T/gradle-play-publisher).

## Version

The version name comes from `-Pcanze.versionName`. A GitHub release passes its tag, and the
leading `v` is dropped. Without the property the version is `2.0.0`.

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
- A suffix such as `-beta1` is ignored for the code.

The largest possible code is 2147483647, so the major version can go up to 214.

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
  # keyAlias=canze_upload_key
  ```

- **On CI:** the same values come from the environment variables `CANZE_KEYSTORE_FILE`,
  `CANZE_KEYSTORE_PASSWORD`, `CANZE_KEY_ALIAS` and `CANZE_KEY_PASSWORD`.
- **Without a keystore and password:** the release build is unsigned. Debug builds are not
  affected.

## Building a release locally

```shell
./gradlew :app:assembleRelease :app:bundleRelease -Pcanze.versionName=2.0.1 -Pcanze.buildNumber=1
```

Outputs:

- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/bundle/release/app-release.aab`

To upload the bundle to Google Play from your machine, put the service account key in
`play-service-account.json` in the repository root (git-ignored), then run:

```shell
./gradlew :app:publishReleaseBundle -Pcanze.versionName=2.0.1 -Pcanze.buildNumber=1
```

The bundle goes to the **internal** track as a **draft**, and you roll it out in the Play Console.
Other tracks are set on the command line:

- `--track production` picks the track.
- `--release-status completed` sends the release out right away instead of leaving a draft.

R8 is still opt-in (`-Pcanze.minify=true`) until the minified build has been checked on a device.

## Firebase

Crashlytics and Analytics are active only when `app/google-services.json` is present. Download it
from the Firebase console for the app `cz.mtrakal.canze`. The file is git-ignored. Without it the
Firebase plugins are not applied, and `Crashlytics` calls do nothing.

## Releasing from GitHub

Publishing a release on GitHub (tag `v2.0.1` or `2.0.1`) runs `.github/workflows/release.yml`. The
workflow:

1. runs the unit tests;
2. builds the signed APK and bundle;
3. uploads the bundle to Google Play (internal track, draft);
4. attaches `CanZE-<version>.apk`, `CanZE-<version>.aab` and the R8 mapping, if any, to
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

### Google Play, the first time

1. **App:** create the app with the application id `cz.mtrakal.canze` and turn on Play App
   Signing. `canze_upload_key` is then the upload key.
2. **First upload:** Google Play accepts API uploads only after the first bundle was uploaded by
   hand. Build it locally (above) and upload it in the Play Console.
3. **Service account:** in Google Cloud, create a service account with the Google Play Android
   Developer API enabled, and create a JSON key for it. In the Play Console under Users and
   permissions, invite the account and give it the release permissions for the app.
