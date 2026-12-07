# Releasing

A release is two files, both signed with the upload key:

- the **fdroid** APK, for GitHub and sideloading;
- the **playstore** App Bundle, uploaded to Google Play with
  [Gradle Play Publisher](https://github.com/Triple-T/gradle-play-publisher).

## Version

The version name comes from `-Pcanze.versionName`. A GitHub release passes its tag, and the
leading `v` is dropped. Without the property the version is `2.0`.

The version code is derived from the name: `major * 10000 + minor * 100 + patch`.

- `2.0` → 20000
- `2.1.3` → 20103
- A suffix such as `-beta1` is ignored, so `2.1.3-beta1` is also 20103.

Google Play needs a higher code for each upload. To upload a fixed build of the same version, pass
the code yourself with `-Pcanze.versionCode=20104`.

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
./gradlew :app:assembleFdroidRelease :app:bundlePlaystoreRelease -Pcanze.versionName=2.0.1
```

Outputs:

- `app/build/outputs/apk/fdroid/release/app-fdroid-release.apk`
- `app/build/outputs/bundle/playstoreRelease/app-playstore-release.aab`

To upload the bundle to Google Play from your machine, put the service account key in
`play-service-account.json` in the repository root (git-ignored), then run:

```shell
./gradlew :app:publishPlaystoreReleaseBundle -Pcanze.versionName=2.0.1
```

The bundle goes to the **internal** track as a **draft**, and you roll it out in the Play Console.
Other tracks are set on the command line:

- `--track production` picks the track.
- `--release-status completed` sends the release out right away instead of leaving a draft.

R8 is still opt-in (`-Pcanze.minify=true`) until the minified build has been checked on a device.

## Releasing from GitHub

Publishing a release on GitHub (tag `v2.0.1` or `2.0.1`) runs `.github/workflows/release.yml`. The
workflow:

1. runs the unit tests;
2. builds the signed APK and bundle;
3. uploads the bundle to Google Play (internal track, draft);
4. attaches `CanZE-<version>.apk`, `CanZE-<version>-playstore.aab` and the R8 mapping, if any, to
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

### Google Play, the first time

1. **App:** create the app with the application id `cz.mtrakal.canze` and turn on Play App
   Signing. `canze_upload_key` is then the upload key.
2. **First upload:** Google Play accepts API uploads only after the first bundle was uploaded by
   hand. Build it locally (above) and upload it in the Play Console.
3. **Service account:** in Google Cloud, create a service account with the Google Play Android
   Developer API enabled, and create a JSON key for it. In the Play Console under Users and
   permissions, invite the account and give it the release permissions for the app.
