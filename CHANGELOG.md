# Changelog — OPD Clinic Record

## v1.011 — 2026-10-30 (versionCode 12)

### Fixed
- **"Upload to Google Drive" opened the general Share screen instead of Drive** (all earlier versions).
  Android 11+ hides other apps unless they are declared; Google Drive is now declared under `<queries>`
  in the manifest, so the button opens Drive's "Save to Drive" screen directly (account and folder are
  chosen there). If Drive is not installed, a message says so.

### Changed
- Excel & Drive tab: one "What to send" choice (daily sheets / monthly workbooks / prescription photos &
  audio / everything) with two clear buttons:
  - **Upload directly to Google Drive**
  - **Share file locally** (WhatsApp, Bluetooth, Quick Share, email… via the phone's Share screen)

### Data-format notes
- None. Android backup unchanged from v1.010: patient records are backed up, the API key is not.

### How to test
1. Install `opd-clinic-record-1.011-test.apk` over 1.010 (data and key kept).
2. Excel & Drive → Export Today's Daily Sheet.
3. Choose "Daily sheets" → Upload directly to Google Drive: Drive's "Save to Drive" screen opens.
4. Share file locally: the phone's Share screen opens with the same file.

## v1.010 — 2026-10-30 (versionCode 11)

Security audit of how an API key could leave the phone during normal use, with fixes.

### Audit findings and fixes
| # | Way a key could leak | Before | Now |
|---|---|---|---|
| 1 | **Debuggable APK**: anyone with USB access to an unlocked phone with developer mode could read the app's private data (API key, patient records) with `run-as` and inspect its pages | All shipped APKs (1.000–1.009) were debuggable | **Fixed**: APKs are no longer debuggable; page inspection explicitly off |
| 2 | **Backups**: key stored in WebView storage, which Android copies to Google Drive backup and phone-to-phone transfer | Key included | **Fixed**: key moved to app-private native storage (`KeyStoreBridge`, `byok.xml`) that backup and transfer rules exclude; old keys migrate automatically |
| 3 | **Autofill / password managers** could offer to save the key field (or patient fields) | Possible | **Fixed**: app pages excluded from autofill; key field has autocomplete off |
| 4 | **Web addresses and phone log** (Logcat) | Key in `?key=` URL | **Fixed in 1.009**: key sent in `x-goog-api-key` header; log lines scrubbed |
| 5 | **Provider error messages** echoing part of a key (for example OpenAI "Incorrect API key provided: sk-...") | Shown in banner | **Fixed**: such text is scrubbed from every banner and log line |
| 6 | **Plain-http custom endpoints** would send the key unencrypted | Allowed | **Fixed**: key is only sent to `https://` addresses |
| 7 | **Malicious content** (for example a doctored prescription photo making the AI return code) | Patient text already escaped | **Hardened**: Content-Security-Policy blocks outside scripts, images, frames, plugins and form posts; register numbers forced to numbers |
| 8 | **Network** | HTTPS with default certificate checks | Unchanged (no certificate-check overrides in the code) |
| 9 | **Third parties** | Key goes only to Google (Gemini) or the provider the user picks | Unchanged. The developer's Firebase (ad edition only) receives just install timestamps, never keys or patient data |
| 10 | **Excel exports, Drive uploads, media file names** | No key | Unchanged (checked) |

Remaining limits (outside the app's control): a rooted or malware-infected phone; the keyboard's clipboard
history after pasting the key; copies of the key saved by versions before 1.010 (old backups, old storage
files). For full peace of mind: restrict the key to the Generative Language API in Google AI Studio / Cloud
Console, and replace it with a new key once.

### Added
- "Protect your key" section in the BYOK Tip card.

### Data-format notes
- The API key moves from WebView localStorage to `shared_prefs/byok.xml` on first start (automatic).
- Patient records stay where they were. Note: they are still included in Android backups (decision pending).

### Verified
- Both APK manifests: not debuggable; backup and transfer rules present.
- Browser tests of the page under the new security policy: save, register, Excel export, photo loading,
  key migration, banner scrubbing, https-only check, Google request allowed, outside image blocked.
- Offline tests: model fallback, quota messages, key only in header, Java log scrubbing.
- On the test phone (installed over 1.009): `run-as` refused ("package not debuggable"), no page-inspection
  socket, no key-like text in the phone log, saved patients kept, key migrated (Settings shows "AI Active").

### How to test
1. Install `opd-clinic-record-1.010-test.apk` over 1.009 (data kept; the key moves automatically).
2. Settings / BYOK shows "AI Active"; tap Verify & Save Key — "verified".
3. Voice Dictate and Camera Capture work as before.
4. With USB connected: `adb shell run-as com.vinyasvastha.opdrecord.test ls` must say the package is not debuggable.

## v1.009 — 2026-10-30 (versionCode 10) — phone test build, released as part of v1.010

### Security / privacy
- **API key no longer in web addresses.** Gemini requests now send the key in the `x-goog-api-key`
  header instead of `?key=` in the URL, so it cannot show up in error messages, network logs or the
  phone's system log. (Verified from the app: Google accepts the header.)
- WebView console messages are scrubbed before they reach the phone's system log (Logcat): anything
  that looks like a Google key (`AIza...`), an OpenAI key (`sk-...`), a `key=` URL parameter or a
  `Bearer` token is replaced with `REDACTED`.
- Removed USB page inspection from the test edition (it was added in v1.007 only for diagnosis).
- Checked: no trace of the user's Gemini key in the phone log, in git history (all branches) or in the
  diagnosis notes. The only key-like value in git is the Firebase project key in
  `android/app/google-services.json` (needed by the ad edition, unrelated to the Gemini key).

### Added
- **Tip card in Settings / BYOK**: which Gemini model does not work on free keys (3.8 Flash /
  `gemini-flash-latest`), the model the app uses (3.6 Flash), the cheapest model that works
  (Flash-Lite / `gemini-flash-lite-latest`), approximate free limits, reset time in IST, paid prices
  and a link to the user's exact limits in AI Studio.
- When Google's free quota is used up, the banner now shows the exact limit Google reports for the
  key's project (for example "limit 20 requests per day for gemini-3.6-flash") and when it resets.

### Verified on the test phone (v1.008, before this change)
- Prescription photo (made-up test prescription): read by `gemini-3.6-flash` in 9.1 s; name, age/sex
  and diagnosis filled in correctly.

### Data-format notes
- None. Records, settings, API key and Excel layout are unchanged.

### How to test
1. Install `opd-clinic-record-1.009-test.apk` over 1.008 (data and key are kept).
2. Settings / BYOK: the yellow "Tip: Which Google Gemini model works" card is shown under the key box.
3. Tap Verify & Save Key — "API Key verified active".
4. Voice Dictate and Camera Capture still fill the review popup within a few seconds.

## v1.008 — 2026-10-30 (versionCode 9)

Fixes Voice Dictation (and prescription scanning) staying on "Processing..." for minutes.

### Root cause (measured on the test phone)
- The app used `gemini-flash-latest`, which Google now points at **Gemini 3.8 Flash**. With a free
  key that model queued requests for minutes — a voice clip took **205 s**, and even a text-only
  request got no answer within 45 s — and then returned **HTTP 429 (quota exceeded)**.
- Gemini's actual work was tiny (about 230 tokens), and recording, WAV conversion (<0.1 s), phone
  network and IPv6 path were all checked and fine.
- Same 3-second clip on other models: **Gemini 3.6 Flash 3.6 s**, **Flash-Lite (3.5) 2.5 s**.

### Fixed
- AI features now use **`gemini-3.6-flash`**, and automatically fall back to
  **`gemini-flash-lite-latest`** if 3.6 is slow, over quota, retired (404) or returns a server error.
  An invalid key stops immediately with a clear message.
- Every AI request is truly cancelled after 30 s per model (previously the screen gave up but the
  request kept running and using quota).
- Requests ask for a fixed answer shape (response schema), low thinking effort and a capped reply
  length, so answers stay short and fast.
- "Verify & Save Key" tests the same models (with the same fallback) as the real features.
- Verified on the test phone: a real 10-second dictation was sent and extracted by
  `gemini-3.6-flash` in **3.0 s** (previously 205 s), and the review popup filled in correctly.
- Error banner now names the actual reason (quota used up / key not valid / no answer in time /
  no internet) instead of always blaming the key.

### Data-format notes
- None. Records, settings, API key and Excel layout are unchanged.

### How to test
1. Install `opd-clinic-record-1.008-test.apk` over the previous version (data and key are kept).
2. Voice Dictate → speak a made-up patient for 10–15 s → Stop & Process: the review popup should
   appear within about 5–10 seconds.
3. Camera Capture of a prescription: review popup within about 10 seconds.
4. If Google's free quota is used up, the banner says so (instead of hanging).

## v1.007 — 2026-10-30 (versionCode 8) — phone test build, released as part of v1.008

### Added
- Step-by-step "Voice:" log messages and time limits around audio conversion and the AI call, so a
  stuck step shows an error instead of "Processing..." forever.
- Test edition (`basic` debug build) only: WebView page inspection over USB (`chrome://inspect`),
  used to diagnose the voice problem. The `ad` edition is unchanged.

## v1.006 — 2026-10-30 (versionCode 7) — phone test build, released as part of v1.008

### Fixed
- **Voice Dictation: "Microphone access denied or unavailable" even though the mic permission was
  allowed.** Android's WebView also needs the `MODIFY_AUDIO_SETTINGS` permission to record audio from a
  web page; it was missing from the manifest. Added (it is granted automatically, no prompt).
- If the microphone (or camera) permission is off when the page asks for it, the app now asks the user
  right then and continues once allowed, instead of failing silently.

### Changed
- Microphone errors now say what went wrong (permission off / mic busy / unavailable) and show the
  technical error name for support.

### Data-format notes
- None. Records, settings and Excel layout unchanged.

### How to test
1. Install `opd-clinic-record-1.006-test.apk` over 1.005 (data and API key are kept).
2. Entry tab: tap Voice Dictation — button turns to "Stop & Process"; speak a short patient summary.
3. Tap Stop — "Extracting..." then the review popup with filled fields.
4. Turn the mic permission off in Android Settings, tap Voice Dictation — the app asks for it again.

## v1.005 — 2026-10-30 (versionCode 6)

### Fixed
- **"Verify & Save Key" failed even with a good key.** The check asked Gemini for at most 1 output
  token. Current Gemini models (3.x, behind `gemini-flash-latest`) "think" before answering and that
  thinking counts toward the limit, so the request could fail. The cap is removed; the check now sends a
  tiny "Reply OK" prompt (still costs almost nothing).
- **Key check always blamed the key.** It now shows the real reason in the banner: key not valid, key
  refused, free quota used up, model not found, no internet, or Google's own error text.

### Changed
- The OpenAI-compatible check uses the same readable error messages.

### Data-format notes
- None. Stored records, settings and Excel layout are unchanged from v1.004.

### How to test
1. Install `opd-clinic-record-1.005-test.apk` over 1.004 (data is kept).
2. Settings: paste a valid Gemini key, tap Verify & Save Key — green "API Key verified active".
3. Change one letter of the key and tap Verify — banner says the key is not valid.
4. Turn on airplane mode and tap Verify — banner says the AI service could not be reached.

## v1.004 — 2026-10-30 (versionCode 5)

Fixes the "nothing works on the phone" report from v1.003.

### Fixed
- **AI features all failed (key test, voice, prescription scan).** The app called Google's
  `gemini-1.5-flash` model, which Google has retired, so every request returned 404 and the app showed
  "Key is invalid or quota exhausted". Now uses `gemini-flash-latest`, which Google keeps pointed at the
  current Flash model.
- **Save / Register / Export could do nothing.** The page was loaded from `file:///android_asset/`, where
  the WebView's database storage is unreliable, and every action stopped silently if the database did not
  open. The page is now served from a secure local address
  (`https://appassets.androidplatform.net/assets/opd-app.html`) via `WebViewAssetLoader`, so the
  database, microphone and internet calls behave like a normal secure website.
- **No silent failures:** if the database still cannot open, patient records are kept in a backup store
  (localStorage) so Save, Register and Export keep working. Form dates, S.No, AI settings and storage mode
  now load even if the database fails.
- **Voice dictation sent corrupt audio:** the recording was WebM but labelled as WAV. It is now converted
  to a real 16 kHz mono WAV before it is sent to Gemini or archived.
- **Mic button stuck on "Processing..."** after an error — it now always resets.
- **Daily Excel re-export created duplicates** (`30_10_2026 (1).xlsx`, `(2)` ...) in Documents on Android
  10+. Re-exporting now overwrites the earlier copy.
- **Full Archive media save:** if Android refuses photos/audio in `Documents/OPD_Records/...`, they are
  saved to `Pictures/OPD_Records/...` (photos) or `Music/OPD_Records/...` (audio) instead of failing.
- Crash risk when "Could not open browser" was shown from a background thread.

### Added
- Any unexpected script error now appears in the on-screen banner, and real AI error messages are shown
  instead of always blaming the key.
- WebView console messages are mirrored to Logcat (tag `OPD_WEB`).

### Changed
- File access from the WebView is turned off (no longer needed; safer).
- New dependency: `androidx.webkit:webkit:1.12.1`.
- Voice dictation and prescription scanning tell you to choose Gemini if another provider is selected.
- `HANDOFF.md`: marked superseded; personal contact detail removed.

### Data-format notes
- **One-time reset on upgrade from v1.003:** because the page now runs from a new (secure) address,
  data saved by v1.003 inside the app (patient register, saved API key, storage mode) is not visible to
  v1.004. Excel files already exported to `Documents/OPD_Records` are not affected. Re-enter the API key
  once in Settings.
- Patient record fields and Excel layout are unchanged.

### How to test
1. Install `opd-clinic-record-1.004-test.apk` (or `-ad`), allow camera and microphone.
2. Patient Entry: fill name + diagnosis, tap Save — green "saved" banner, S.No goes up by 1.
3. Today's Register: the patient appears; the × button deletes it.
4. Excel & Drive: Export Daily Sheet twice — only one `dd_mm_yyyy.xlsx` in `Documents/OPD_Records/Working`.
5. Settings: paste a Gemini key, tap Verify — "API Key verified active".
6. Voice Dictation: speak a short patient summary, tap Stop — review popup with extracted fields.
7. Prescription photo: snap a prescription — review popup appears; in Full Archive mode the photo is saved.
