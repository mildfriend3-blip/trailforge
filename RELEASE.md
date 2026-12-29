# Release Engineering Guide — TrialForge AI

This document describes how **TrialForge AI** (`com.syntaxterrors.trialforgeai`) is built, signed, verified, and released via GitHub Actions and Google Play Console.

## 1. Versioning

Update `versionCode` and `versionName` in `app/build.gradle.kts` before tagging a release:

- `versionCode`: Monotonically increasing integer (e.g., `1`, `2`, `3`)
- `versionName`: Semantic version matching the git tag without `v` (e.g., `1.0.0` for tag `v1.0.0`)

## 2. Required GitHub Actions Secrets for Signed Releases

To generate a **signed Release APK** and **signed Android App Bundle (`.aab`)** in `.github/workflows/android-release.yml`, add the following repository secrets in **GitHub -> Settings -> Secrets and variables -> Actions**:

| Secret Name | Description | Notes |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded upload keystore (`.jks`) | Generate with `base64 -w 0 my-upload-key.jks` (Linux) or `base64 -i my-upload-key.jks` (macOS). |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore store password | Mapped to Gradle signing `STORE_PASSWORD`. |
| `ANDROID_KEY_ALIAS` | Key alias inside the keystore | `app/build.gradle.kts` `signingConfigs.release` expects `upload` to preserve existing Play Store upload key compatibility. |
| `ANDROID_KEY_PASSWORD` | Private key password | Mapped to Gradle signing `KEY_PASSWORD`. |

> **Security & Play Store Compatibility**:
> - Never commit `.jks` files or passwords to Git.
> - Do **not** rotate or replace an existing Play Store upload key unless explicitly coordinated through Google Play Console App Signing key reset.
> - When these secrets are **not** configured, `.github/workflows/android-release.yml` intentionally skips signed release compilation and attaches only a clearly labeled **debug testing APK** (`TrialForgeAI-<tag>-debug-testing.apk`) so a debug build is never mislabeled as production-ready.

## 3. Automated Release Flow (`v*` Tags)

1. Verify `main` passes `.github/workflows/android-ci.yml`.
2. Create and push an annotated version tag:
   ```bash
   git tag -a v1.0.0 -m "Release TrialForge AI v1.0.0"
   git push origin v1.0.0
   ```
3. `.github/workflows/android-release.yml` automatically:
   - Validates the Gradle wrapper and runs `:app:testDebugUnitTest` and `:app:lintDebug`.
   - Builds signed `:app:assembleRelease` + `:app:bundleRelease` (if signing secrets exist) or `:app:assembleDebug` testing APK (if signing secrets are absent).
   - Computes `SHA256SUMS.txt`.
   - Publishes a GitHub Release with attached deliverables and release notes using `GITHUB_TOKEN`.

## 4. Artifact Outputs

- **Debug Testing APK**: `app/build/outputs/apk/debug/app-debug.apk` -> published as `TrialForgeAI-<tag>-debug-testing.apk`
- **Signed Release APK** (when signing configured): `app/build/outputs/apk/release/app-release.apk` -> published as `TrialForgeAI-<tag>-release.apk`
- **Signed Release AAB** (when signing configured): `app/build/outputs/bundle/release/app-release.aab` -> published as `TrialForgeAI-<tag>-release.aab`
- **Checksums**: `SHA256SUMS.txt`

## 5. Google Play Console Checklist

See [`docs/PLAY_STORE_AND_SECURITY.md`](docs/PLAY_STORE_AND_SECURITY.md) for Play App Signing SHA-256 Firebase registration, live Privacy Policy & Data Deletion URLs, Data Safety answers, and Health Apps non-medical declaration steps.
