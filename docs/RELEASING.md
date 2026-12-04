# Releasing Gym Days

**The owner performs these steps. Nobody else (including an AI agent) creates, sees or handles the real keystore or its passwords.** Keep the keystore and passwords in a password manager and make an offline backup. If the keystore is lost, existing installs cannot be updated by a new APK, because Android requires the same signing key.

The release workflow (`.github/workflows/release.yml`) runs when a tag starting with `v` is pushed. It runs the unit tests, builds a signed, minified release APK, writes a SHA-256 file and publishes both on a GitHub Release.

## One-time setup

1. Create the keystore on your own machine, outside the repository. `*.jks`, `*.keystore` and `keystore.properties` are already git-ignored.

   ```
   keytool -genkeypair -v -keystore gymdays-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias gymdays
   ```

   `keytool` prompts for the passwords. Choose strong ones and record them. The alias above is `gymdays`; use the same value for `GYMDAYS_KEY_ALIAS`.

2. Base64-encode it (single line, no wrapping).

   - Linux: `base64 -w0 gymdays-release.jks > gymdays-release.jks.b64`
   - macOS: `base64 -i gymdays-release.jks -o gymdays-release.jks.b64`
   - Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("gymdays-release.jks")) | Set-Content -NoNewline gymdays-release.jks.b64`

3. Set the four repository secrets with the GitHub CLI. Commands without `<` prompt for the value, so it stays out of shell history. Do not paste secrets into chat.

   ```
   gh secret set GYMDAYS_KEYSTORE_BASE64 < gymdays-release.jks.b64
   gh secret set GYMDAYS_KEYSTORE_PASSWORD
   gh secret set GYMDAYS_KEY_ALIAS
   gh secret set GYMDAYS_KEY_PASSWORD
   ```

   Delete the `.b64` file afterwards. Keep the `.jks` backed up somewhere safe.

## Each release

1. Bump `versionCode` (must increase every release) and `versionName` in `app/build.gradle.kts`.
2. Merge to the default branch and check CI is green.
3. Run `gh workflow run release.yml --ref main` to build a signed candidate. Download the APK from the workflow run's artifacts and complete the device checks below. Tag the tested commit when ready to publish:

   ```
   git tag v1.0.0
   git push origin v1.0.0
   ```

4. Open the Release page when the workflow finishes. It contains `gym-days-v1.0.0.apk` and `gym-days-v1.0.0.apk.sha256`.
5. Before announcing, install the APK from the Release on a real phone and run `docs/QA-checklist.md`.

### Assets required for in-app updates

Keep both `gym-days-v<version>.apk` and `gym-days-v<version>.apk.sha256` on the release. Settings > About looks up those exact names using the release tag.
The workflow runs `sha256sum "${apk}" > "${apk}.sha256"`. It writes one line containing 64 hexadecimal digits, two spaces, the exact APK filename and a trailing newline.

## Building locally

`./gradlew assembleRelease` with the four `GYMDAYS_*` environment variables unset produces an **unsigned** minified APK (not installable). With all four set (`GYMDAYS_KEYSTORE_PATH`, `GYMDAYS_KEYSTORE_PASSWORD`, `GYMDAYS_KEY_ALIAS`, `GYMDAYS_KEY_PASSWORD`) it is signed. Set them only in your own shell session.

## Before the first public release

- The Licenses & credits screen includes the release dependency inventory and notices in `app/src/main/res/raw/third_party_notices.txt`. Refresh them when dependency versions change.
- Run the QA checklist on a device (TalkBack, share sheet, file picker, Open-with, restore UI).
- Smoke-test a signed release build, not only debug: open each screen that uses serialization (import, export, share), Room and the YouTube player. R8 problems only appear in minified builds, and `app/proguard-rules.pro` has not been proven on a device yet.
