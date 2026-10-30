# Changelog — OPD Clinic Record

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
