# Contributing to TrialForge AI

Thank you for contributing to **TrialForge AI** by **SyntaxTerrors**.

## Development Workflow

1. Create a feature branch from `main` (e.g., `feat/crf-codelist-import` or `fix/pdf-ocr-fallback`).
2. Keep changes focused and preserve existing MVVM boundaries (`ui/`, `data/`, `domain/`, `core/`).
3. Never commit secrets, API keys, `.env`, `.jks` keystores, `debug.keystore`, `debug.keystore.base64`, or service-account JSON files.
4. Preserve user-level isolation in `firestore.rules` and keep clinical candidate outputs clearly distinguished from human-approved records.

## Pre-PR Verification Checklist

Run all local checks before opening a pull request:

```bash
# 1. Unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# 2. Android Lint
./gradlew :app:lintDebug

# 3. Debug APK build
./gradlew :app:assembleDebug

# 4. Firestore security rules tests (when Firestore emulator is running on 127.0.0.1:8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## Pull Request Guidelines

- Describe the user-facing or engineering change clearly.
- Confirm whether `firestore.rules`, `firebase-blueprint.json`, or `AndroidManifest.xml` changed and explain why.
- Verify CI passes in `.github/workflows/android-ci.yml`.
