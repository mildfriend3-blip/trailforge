# TrialForge AI — Google Play Store & Security Readiness Checklist

Developer / Team: **SyntaxTerrors**
Application ID: `com.syntaxterrors.trialforgeai`
Version: `1.0.0` (`versionCode = 1`)
Target SDK: `37` | Min SDK: `24`

---

## 1. Non-Medical Research Classification (Play Health Apps Declaration)
- TrialForge AI is a **clinical research documentation and study-design assistance tool** for clinical data managers and study designers.
- It does **not** diagnose, treat, triage, prescribe, or manage patient medical care.
- Do **not** upload patient-identifiable health records (PHI). Explicit warnings appear during Sign-In, per-upload AI consent, Settings, and SDTM/CRF exports.

## 2. Privacy & Data Safety Worksheet Summary
- **Account Information**: Google display name & email (collected for user-isolated authentication).
- **User-Created Content**: Study titles, protocol metadata, extracted concepts, CRF specifications, SDTM mappings, audit events (stored under `/users/{userId}/...` in Cloud Firestore).
- **Protocol PDF Processing**: User-selected PDFs are read locally; text/page previews are sent to Google Gemini via Firebase AI Logic only after explicit per-upload consent.
- **Encryption**: TLS in transit; private internal app cache (`allowBackup="false"`, `networkSecurityConfig` enforces HTTPS only).
- **Deletion**: Users can delete individual studies/documents or invoke **Delete Account & All Study Data** directly inside Settings.

## 3. Permissions Minimized
- `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` only.
- Uses Android Storage Access Framework (`OpenDocument` / `CreateDocument`) and `FileProvider` — zero storage or media permissions requested.

## 4. Items Required Before Play Console Production Submission
1. **Upload Keystore**: Generate a production upload `.jks` keystore locally and set `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` in CI/environment when running `./gradlew :app:bundleRelease`.
2. **Release SHA-256 Fingerprint**: Register your Google Play App Signing SHA-256 certificate in Firebase Console for `com.syntaxterrors.trialforgeai` so Google Sign-In works in Play-distributed builds.
3. **Public URLs**: Host a live Privacy Policy URL and Account/Data Deletion web URL (replacing the placeholder shown in `PrivacyPolicyDialog`: `https://syntaxterrors.example.com/trialforge/privacy` and `support@syntaxterrors.example.com`).
4. **Play Console Content**: Upload app screenshots, feature graphic (`1024x500`), and complete the Data Safety + Health Apps declarations.
