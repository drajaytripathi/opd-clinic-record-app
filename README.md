# OPD Clinic Record

A simple Android app for recording outpatient (OPD) visits quickly, with optional voice and prescription-photo entry.

## What it does

A busy clinic needs a fast daily register. OPD Clinic Record lets you enter each patient visit on your phone, keeps a register for the day, and saves the records as Excel sheets you can open on any computer or upload to Google Drive. It works fully by hand with no account and no key. If you add your own AI key, you can also fill the form by speaking or by photographing a prescription.

## Key features

- **Patient Entry:** serial number, date, name, age/sex, mobile number, address/village, provisional diagnosis and clinical notes or prescription text.
- **Today's Register:** a table of the day's patients.
- **Excel export:** daily sheets and monthly workbooks (`.xlsx`), saved on the phone under `Documents/OPD_Records`.
- **Google Drive upload:** send daily sheets, monthly workbooks, prescription photos and audio straight to Google Drive's "Save to Drive" screen, or share them locally (WhatsApp, Bluetooth, Quick Share, email).
- **Voice dictation (optional):** speak a patient's details and the AI fills the form.
- **Prescription photo scan (optional):** photograph a prescription and the AI reads it.
- **Bring your own AI key:** Google Gemini (recommended, has a free tier), OpenAI, or any OpenRouter/Groq/DeepSeek-style endpoint with a custom base URL.
- **Media choice:** decide whether photos and voice notes are kept when you save.

## Download and install

Get the latest APK from the [latest release](https://github.com/drajaytripathi/opd-clinic-record-app/releases/latest) (currently v1.011). Two builds are attached:

- `opd-clinic-record-<version>-test.apk` - testing edition, always unlocked.
- `opd-clinic-record-<version>-ad.apk` - user edition, with a 45-day trial and in-app purchase unlock.

Requires Android 7.0 (API 24) or newer. Allow "install from unknown sources" to install an APK from outside the Play Store. There is no Windows companion.

## Tech stack

- Native Android app in Java: a thin shell around a WebView.
- The screen is one HTML page with plain JavaScript (`opd-app.html`), with the SheetJS library bundled to write Excel files.
- Gradle (Android Gradle Plugin 8.5.2), compile/target SDK 35, `androidx.core`, `androidx.webkit`.
- User edition only: Google Play Billing, Firebase Firestore and Firebase App Check.

## How to build

Requirements: JDK 17, Android SDK 35 and Gradle.

```
cd android
gradle assembleBasicDebug     # testing edition, no extra setup
gradle assembleAdDebug        # user edition
```

The user edition needs a Firebase config file. It is intentionally not in this repository: add your own Firebase config file at `android/app/google-services.json` before building it. The testing edition builds without it.

APKs are written under `android/app/build/outputs/apk/`.

## Project structure

```
android/
  app/src/main/        shared code, the HTML screen, icons, manifest
  app/src/basic/       testing edition (always unlocked)
  app/src/ad/          user edition (trial, billing, unlock screen)
tools/                 small helper script for pushing changes
```

## Privacy and data

- Patient records stay on the phone: in the app's own storage and in the Excel files it saves under `Documents/OPD_Records`.
- Nothing is sent anywhere unless you ask. Uploading to Google Drive or sharing a file only happens when you tap the button.
- AI features are off until you paste your own API key. When you use voice or photo entry, that audio or image is sent to the AI provider you chose, using your key. The key is kept in app-private storage and is excluded from Android backups.
- The app allows Android's normal device backup for patient records.
- The user edition contacts Firebase to read a server clock for the trial period.

## License

All rights reserved.