# Release APK — preparation checklist (NOT yet active)

Status: prepared only. Current publishing is unchanged: `.github/workflows/android.yml`
builds `assembleDebug`, signs with the stable debug key restored from the
`DEBUG_KEYSTORE_BASE64` secret, and publishes `AmarHisab.apk` to the `latest` release.
Do not switch to release signing until the release secrets below exist — doing so
before then would break the working download.

## Already in place (verified in repo)

- `app/build.gradle.kts` already defines a `release` signing config reading
  environment variables only: `KEYSTORE_PATH` (fallback file `my-upload-key.jks`),
  `STORE_PASSWORD`, `KEY_PASSWORD`, key alias `upload`. No release password
  fallbacks exist in code; the debug config keeps the standard `android`/`android`.
  Note the file header: that Gradle file is managed by AI Studio — coordinate edits there.
- `.gitignore` ignores `debug.keystore`, `*.jks`, `*.keystore`, `*.p12`, `keystore.properties`.
  Never commit a keystore.

## Steps when Sharif is ready (human, offline first)

1. Generate a release keystore offline (e.g. Android Studio / `keytool`), alias `upload`
   (or update `keyAlias` in Gradle to match). Back it up in at least two safe places:
   losing it means users cannot update over the old APK.
2. Base64-encode the `.jks` file.
3. Add GitHub Actions secrets (Settings -> Secrets and variables -> Actions),
   names only listed here, never commit values:
   - `RELEASE_KEYSTORE_BASE64`
   - `RELEASE_STORE_PASSWORD`
   - `RELEASE_KEY_PASSWORD`
4. Apply the workflow diff below in a branch/PR, run it, verify the APK installs
   and updates over the current debug-signed build. Note: switching signing keys
   means existing users may need to uninstall/reinstall once — announce that.
5. Only then merge to `main`.

## Exact workflow diff to apply AFTER secrets exist

In `.github/workflows/android.yml`, replace the debug keystore restore +
`assembleDebug` steps with:

```yaml
      - name: Restore release keystore
        env:
          RELEASE_KEYSTORE_BASE64: ${{ secrets.RELEASE_KEYSTORE_BASE64 }}
        run: |
          if [ -z "$RELEASE_KEYSTORE_BASE64" ]; then
            echo "::error::RELEASE_KEYSTORE_BASE64 secret is missing"
            exit 1
          fi
          echo "$RELEASE_KEYSTORE_BASE64" | base64 -d > "$RUNNER_TEMP/release.jks"

      - name: Build release APK
        env:
          KEYSTORE_PATH: ${{ runner.temp }}/release.jks
          STORE_PASSWORD: ${{ secrets.RELEASE_STORE_PASSWORD }}
          KEY_PASSWORD: ${{ secrets.RELEASE_KEY_PASSWORD }}
        run: |
          chmod +x gradlew
          ./gradlew assembleRelease
```

And update the copy step source path from
`app/build/outputs/apk/debug/app-debug.apk` to
`app/build/outputs/apk/release/app-release.apk`
(keep the published asset name `AmarHisab.apk` and tag `latest` so the landing
page download link keeps working).

Alternative safer rollout: keep the debug job as-is and add a separate
`workflow_dispatch`-only release job first; switch the `latest` publisher
to release only after a verified release build.
