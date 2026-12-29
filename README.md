# TrialForge AI

[![Android CI](https://github.com/mildfriend3-blip/trailforge/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/mildfriend3-blip/trailforge/actions/workflows/android-ci.yml)
[![Download APK](https://img.shields.io/badge/Download-Android%20APK-168BCE?style=for-the-badge&logo=android&logoColor=white)](https://github.com/mildfriend3-blip/trailforge/actions/runs/52525304289)
[![GitHub Releases](https://img.shields.io/badge/GitHub-Releases-24292F?style=for-the-badge&logo=github)](https://github.com/mildfriend3-blip/trailforge/releases)

**AI-powered clinical study build platform transforming digital protocols into structured CRF specifications, candidate SDTM mappings, and evidence-linked study documentation.**

Developed by **SyntaxTerrors** for **NEST 3.0 — Problem Statement 03**.  
Package ID: `com.syntaxterrors.trialforgeai` | Version: `1.0.0` (`versionCode = 1`)

> **Important Notice**: TrialForge AI is a clinical research documentation and study-design tool. It is **not** a medical diagnosis, triage, or treatment application. Do **not** upload patient-identifiable health records (PHI).

---

## 📲 Download TrialForge AI

### <a href="https://github.com/mildfriend3-blip/trailforge/releases">⬇️ Download APK from GitHub Releases</a>

The latest successful CI build is also available for testing:

**[Open the latest successful APK build — GitHub Actions Run #10](https://github.com/mildfriend3-blip/trailforge/actions/runs/52525304289)**

Open the run's **Artifacts** section and download `TrialForgeAI-debug-apk`. Extract the ZIP to get the APK and checksum. Actions artifacts expire after the retention period; GitHub Releases are the permanent public download location.

> **Current build:** Debug testing APK, version 1.0.0. It is intended for installation and evaluation, not production Play Store distribution. A release asset will appear in GitHub Releases after the tagged release workflow completes.

### Which Build Should You Download?

| Artifact | Purpose | Notes |
|---|---|---|
| **Debug APK** (`app-debug.apk` / `TrialForgeAI-v*-debug-testing.apk`) | Testing, QA, and evaluation | Signed with Android debug key. Intended for test devices only; not for production Play distribution. |
| **Signed Release APK** (`TrialForgeAI-v*-release.apk`) | Direct Android device installation | Built only when release upload signing secrets are configured. Signed with the team's upload key. |
| **Signed Release AAB** (`TrialForgeAI-v*-release.aab`) | Google Play Console distribution | Android App Bundle uploaded to Google Play; Google Play App Signing delivers optimized APKs to users. |

### Android Installation Instructions

1. Download the desired `.apk` file from **GitHub Releases** (or extract the `TrialForgeAI-debug-apk` artifact from **GitHub Actions**) along with the checksum file included in the download.
2. Verify file integrity before installing:
   ```bash
   # Linux
   sha256sum -c SHA256SUMS.txt

   # macOS
   shasum -a 256 -c SHA256SUMS.txt
   ```
3. Install on an Android device (Android 7.0 / API 24 or higher):
   - **Direct device install**: Open the `.apk` on your Android phone and allow **Install unknown apps** if prompted.
   - **ADB install**:
     ```bash
     adb install -r app-debug.apk
     ```

---

## Application Features (13 Functional Screens)

1. **Splash Screen**: Branded Midnight Navy launch animation and session bootstrap.
2. **Onboarding Flow (3 Screens)**: Protocol intelligence, CRF/SDTM studio, and end-to-end traceability overview.
3. **Authentication Screen**: Google Sign-In via Jetpack Credential Manager with automatic session restoration.
4. **Home Dashboard**: Real-time metrics (active studies, uploaded protocols, docs awaiting processing, pending CRFs/SDTM mappings) and audit activity.
5. **Study Workspace**: Create, edit, select, and cascade-delete isolated clinical studies with readiness progress tracking.
6. **Protocol Upload**: PDF validation (`application/pdf`, `%PDF-` signature, 25 MB cap), SHA-256 hashing, per-upload AI consent confirmation, retry/cancel, and local PDF page preview.
7. **Protocol Intelligence**: Structured study title, phase, design, arms, eligibility criteria, endpoints, visit schedule, assessments, and safety sections with source page & verbatim passage citations.
8. **CRF Builder**: Create, edit, approve/reject, and manage Case Report Form variables, units, codelists, required flags, and visit assignments.
9. **SDTM Mapping Studio**: Inspect, edit, and approve/reject AI-proposed candidate CDISC SDTM domain/variable mappings with explicit non-regulatory candidate disclaimers.
10. **Traceability Engine**: Interactive 4-step lineage (`Protocol Source -> Extracted Concept -> CRF Field -> Candidate SDTM`) with search and PDF page jump.
11. **Validation Centre**: Independent deterministic rule checks (`DeterministicValidator`) for missing evidence, conflicting phase/ID, visit mismatches, unmapped CRFs, and expert review gate.
12. **Human Review & Audit History**: Tabbed review queue comparing proposed outputs against verbatim protocol passages plus chronological audit trail.
13. **Export Centre & Settings/Governance**: Real offline-capable exports in **CSV**, **XLSX (CRF)**, **XLSX (SDTM)**, **PDF (Traceability Report)**, **PDF (Study Summary)**, and **JSON** via Android Share Sheet or Save to Device, plus Midnight Navy / Clinical Daylight theme toggle, Privacy Policy, and full Account & Data Deletion.

---

## Screenshots

> Replace these placeholders with genuine device captures before public release.

| Dashboard & Workspace | Protocol Intelligence & Page Evidence | CRF Builder & SDTM Studio | Traceability, Validation & Exports |
|---|---|---|---|
| *Placeholder: `docs/screenshots/01_dashboard.png`* | *Placeholder: `docs/screenshots/02_intelligence.png`* | *Placeholder: `docs/screenshots/03_crf_sdtm.png`* | *Placeholder: `docs/screenshots/04_trace_export.png`* |

---

## Architecture Overview

TrialForge AI follows **MVVM** with clean separation across UI, data repositories, and domain engines:

- **UI Layer (`ui/`)**: Jetpack Compose Material 3 screens, adaptive `NavigationBar` (phones) / `NavigationRail` (tablets), `TrialForgeViewModel`, and type-safe `@Serializable` Navigation Compose routes.
- **Data Layer (`data/`)**: Kotlin Firestore models (`@Keep`, `@IgnoreExtraProperties`, `@DocumentId`, `@ServerTimestamp`) and `StudyRepository` reading/writing strictly under `/users/{userId}/...` on a named Cloud Firestore database with offline cache persistence.
- **Domain Engines (`domain/`)**:
  - `PdfEngine`: ContentResolver ingestion, header/size verification, SHA-256 checksum, `pdfbox-android` page text extraction, `PdfRenderer` bitmap generation for previews and scanned-page OCR fallback, and canonical path confinement.
  - `GeminiProtocolExtractor`: Firebase AI Logic (`Firebase.ai`) structured JSON schema extraction (`gemini-4-hydrogen` primary + `gemini-3.5-flash-lite` fallback) protected by Firebase App Check.
  - `DeterministicValidator`: Repeatable rule validation completely independent of LLM calls.
  - `ExportEngine`: Real local CSV, OpenXML XLSX, multi-page PDF, and structured JSON writer with `FileProvider` confinement.

---

## Technology Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, Navigation Compose (`@Serializable`)
- **Backend & Persistence**: Firebase Authentication (Google Sign-In via Credential Manager), Cloud Firestore (named database + zero-trust `firestore.rules`), Jetpack DataStore Preferences
- **AI & Security**: Firebase AI Logic (`Firebase.ai`), Firebase App Check (`DebugAppCheckProviderFactory` in debug, `RecaptchaAppCheckProviderFactory` in release)
- **PDF & Exports**: `pdfbox-android`, Android `PdfRenderer`, Android `PdfDocument`, `ZipOutputStream` OpenXML XLSX, `org.json`
- **Testing & Quality**: JUnit 4, Robolectric (`@Config(sdk = [36])`), Compose UI Test, Android Lint, Firebase Firestore Emulator rules tests (`node --test firestore.test.js`)

---

## Local Installation & Build Instructions

### Prerequisites
- JDK 21 (Temurin recommended; configured in CI)
- Android SDK with **Compile SDK 37** (`android-37`) and Build Tools installed
- Optional: Node.js 20+ and Firebase CLI for running `firestore.test.js` locally

### Build & Test Commands
```bash
# Run JVM unit tests & Robolectric UI tests
./gradlew :app:testDebugUnitTest

# Run Android Lint checks
./gradlew :app:lintDebug

# Build debug APK
./gradlew :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

---

## Firebase Setup Instructions

1. Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` point to your Firebase project and named Firestore database (`firestore_database_id`).
2. Register your debug and Google Play App Signing **SHA-1 / SHA-256** fingerprints in Firebase Console so Google Sign-In works in both debug and release builds.
3. Deploy `firestore.rules` to your Firebase project (`firebase deploy --only firestore:rules`) and verify locally against the emulator:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
4. Enable **Firebase AI Logic** and **Firebase App Check** (Play Integrity / reCAPTCHA Enterprise) in Firebase Console.

---

## Environment Configuration

- **Gemini API Keys**: TrialForge AI uses **Firebase AI Logic (`Firebase.ai`)** with App Check — no client-side `GEMINI_API_KEY` is needed or packaged (`.env.example` intentionally leaves `GEMINI_API_KEY` commented out).
- **Local Release Signing (Optional)**: Do **not** commit `.jks` keystores or passwords. Supply environment variables locally or via GitHub Actions Secrets as described in [`RELEASE.md`](RELEASE.md).

---

## Security Information

- **Zero-Trust Cloud Isolation**: `firestore.rules` enforces `request.auth != null && request.auth.uid == userId` across all collections and validates field schemas, timestamps, and immutable keys.
- **Transport & Storage Hardening**: `network_security_config.xml` disables cleartext HTTP (`cleartextTrafficPermitted="false"`), `allowBackup="false"` prevents unencrypted device backups, `FileProvider` is restricted exclusively to `exports/`, and `PdfEngine`/`ExportEngine` enforce canonical directory confinement.
- **No Committed Credentials**: Signing keys, `.env`, `debug.keystore`, `debug.keystore.base64`, and service-account files are excluded via `.gitignore`.
- See [`docs/PLAY_STORE_AND_SECURITY.md`](docs/PLAY_STORE_AND_SECURITY.md) for Play Store Data Safety and Health Apps compliance details.

---

## Release Information

- **CI Pipeline (`.github/workflows/android-ci.yml`)**: Runs on pushes to `main`, pull requests, and manual dispatch; validates Gradle wrapper, runs unit tests, lint, Firestore rules sanity checks, builds `app/build/outputs/apk/debug/app-debug.apk`, generates SHA-256 checksums, and uploads downloadable artifacts.
- **Release Pipeline (`.github/workflows/android-release.yml`)**: Triggered by semantic version tags (`v*`, e.g., `v1.0.0`). See [`RELEASE.md`](RELEASE.md) for required secrets and release artifact details.
