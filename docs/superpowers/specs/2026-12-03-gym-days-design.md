# Gym Days — Design (PRD + TRD + App Flow + Security)

Date: 2026-12-03 · Status: reviewed (builder check done), pending owner approval

## 0. Intent

The owner trains on a two-day split prescribed by their gym (handwritten sheet, "Workout Routine for 2 months"). They turned it into a PDF (`D:\gym routine\output\pdf\Two-Month Gym Routine - Pictures and Videos.pdf`) with exercise guides, pictures, YouTube demos and an 8-week fillable log. A PDF is clumsy to update at the gym. **Gym Days** replaces it with an Android app that keeps the PDF's structure, adds check-off tracking, lets them build new routines from an internet exercise library, and share routines with a few gym friends as files.

Audience: the owner plus a handful of gym friends, all on Android. Not a Play Store product.

**The PDF is the reference** for content, structure and tone (exercise order, sets × reps, equipment notes, form cues, video links, 8-week log, weekly notes).

## 1. Goals, non-goals, anti-goals

Goals
1. Ship the PDF routine built in ("X-Treme 2-Month"), with its 19 exercises, cues, pictures and the exact 19 YouTube links from the PDF.
2. Fast at-the-gym logging: pick today's day, tick each exercise when its sets are done, adjust weight only when it changed.
3. History that mirrors the PDF's 8-week grid (W1–W8 × exercise, date row, weekly notes) plus per-exercise weight trend.
4. Build/edit routines using a searchable 800+ exercise library with pictures and instructions; custom exercises when no match.
5. Pin a YouTube video to any exercise; plays in-app.
6. Share a routine as a `.gymdays` file; import it on another phone. Full backup/restore via the same mechanism.
7. Local profile.

Non-goals (v1)
- Accounts, login, server, cloud sync, social feed.
- iOS. Play Store publishing.
- Per-set rep/weight logging, rest timer, plate calculator, nutrition, reminders/notifications.
- In-app YouTube search (needs an API key; see §5.6).

Anti-goals (failure even if it "works")
- Logging a session takes more taps than writing in the PDF.
- Anything breaks or blocks when the gym has no signal.
- An imported file from a friend can crash the app, overwrite the user's data, or reach anything outside the app's own storage.
- Data leaves the phone without the user explicitly exporting it.

## 2. Constraints

- Android only, native: **Kotlin + Jetpack Compose + Room** (owner's choice).
- Fully offline-first. Internet used only for: library refresh, fetching exercise images, playing YouTube.
- Distribution: signed APK attached to GitHub Releases; friends sideload.
- Source on a new **public** GitHub repository named `gym-days` under the owner's logged-in account (owner's choice: friends download APKs from Releases without accounts); the app source lives in `D:\gym routine\gym-days\` (source materials — the photo and PDFs — stay outside the repo).
- Workflow: planning by Opus 5.5; implementation by GPT 6.2 (Codex) working from the implementation plan; Opus reviews.
- All dependencies must be permissively licensed (Apache-2.0 / MIT / BSD / public domain). Exercise data: Free Exercise DB (Unlicense) and Open Exercise Illustrations (CC0).

## 3. Approaches considered

| Option | Trade-off | Decision |
|---|---|---|
| Native Kotlin + Compose + Room | Best UI/offline/file handling on Android; tooling already installed; Android only | **Chosen** by owner |
| Flutter | Android + iOS from one codebase; plugin-based file/YouTube handling; iOS install needs Mac + paid Apple account | Rejected: no iOS need |
| React Native / Expo | JS/TS, cross-platform; weaker offline DB/file handling; cloud builds | Rejected |

YouTube: owner chose **hybrid** — built-in exercises keep the PDF's curated videos; for any other exercise a "Find on YouTube" button opens a YouTube search, the user pastes back the chosen link, which is then pinned and plays in-app. (Rejected: search-link-only — leaves the app every time; in-app search via API — key management, 100-search/day quota.)

Data scope: owner chose **local-only** (no accounts). Profile is local; sharing is by file.

## 4. Product requirements (PRD)

### 4.1 Today (home)
- Opens on today's date (tap date to back-date a session).
- Shows the **active routine's** days as cards (name, focus subtitle, exercise count, "done this week" mark).
- "Next up" hint = the day done least recently in the active routine. Hint only; any day can be chosen. No weekday binding, no forced rotation.
- "This week" strip: which days were done on which dates in the current week of the cycle.

```
Gym Days                         Wed 9 Dec  ▾
This week: Mon ✓ Day 1   Wed ·
Next up:   Day 2  (last done 8 days ago)
 [ Day 1 · Chest, shoulders & triceps · 9 · Mon ✓ ]
 [ Day 2 · Back, biceps & legs · 10              ]
 [Today]  [Routines]  [History]  [Profile]
```

### 4.2 Workout session
- Selecting a day starts (or resumes, if one exists for that day+date) a session.
- List of the day's exercises in order: checkbox, name, sets×reps, weight chip, `›` to guide.
- Ticking = "all sets of this exercise done today". Saved immediately (no data loss if app is killed).
- Weight chip pre-fills with the last logged value for that exercise in this routine; tap to edit. Value types: number in user's unit, `BW` (bodyweight), or `Assist N` (for assisted machines — PDF asks to log assistance setting; owner confirmed it is a **weight**, e.g. "Assist 25 kg", so it converts kg↔lb like any load, and in trend charts a **lower** assist value is shown as progress). Unit switch kg/lb in profile; stored canonical in kg with original entry preserved (see TRD).
- Optional per-exercise note (e.g. machine seat setting) and per-session note.
- Progress "4 / 9 done"; **Finish workout** stamps finish time. A session not finished stays resumable that day; on a later day it is shown as finished-incomplete.
- Untick allowed.

### 4.3 Exercise guide
- Pictures (start/finish frames from library or user photos), equipment line ("SEATED DIP MACHINE SHOWN"), form cues, step instructions, primary muscles.
- Pinned video plays inside the app; "Find on YouTube" (opens YouTube app/browser search for "<name> proper form"); "Paste video link" / replace / remove.
- Built-in routine cues and equipment notes come verbatim from the PDF, including the trainer note about one-arm row and walking lunge rep counting.

### 4.4 History
- **Grid view** per day (mirrors PDF log): rows = exercises, columns = W1…W8 of the current cycle, top row = session date (D/M), cells = weight logged (latest session in that week if more than one; others visible on tap). Weekly notes row W1…W8, editable.
- Cycle selector (past cycles readable).
- **Exercise detail**: list of all sessions + simple weight-over-time line chart.
- Session list (calendar-ish list) with tap-to-edit (fix a wrong weight).

### 4.5 Routines
- List routines; one is **active** (drives Today). Switch active.
- Create / duplicate / rename / delete routine. Delete asks for confirmation and states that history for it is deleted too.
- Routine = ordered days; day = name + focus subtitle + ordered exercises with sets, reps (integer or text like "12 each side"), optional note.
- Add exercise: search library (name, muscle, equipment filters) → pick → set sets×reps. Or "Custom exercise": name, optional photos (camera/gallery), cues, video link.
- Reorder via drag. Editing a routine never rewrites past session data.
- Cycle: routine has a cycle length (default 8 weeks; built-in = 8). A cycle starts on its start date (default: date of first session); week N = days [start+7(N−1), start+7N). After the last week the app offers "Start new cycle" or "Switch routine". Sessions logged after a cycle ends still save (week shown as W9+ "overtime", grid grows extra columns) until the user decides.
- Cycle rules (planner's calls): sessions are only logged against the **active** routine (Today shows only it). Switching active routine does not end its open cycle; switching back continues the same cycle with weeks still counted by date (gaps show as empty weeks). A back-dated session earlier than the open cycle's start date moves that cycle's start back to the session date. Each routine has at most one open cycle.
- Built-in routine: seeded **once** on first run as an ordinary routine (fully editable/deletable). `builtInKey` only enables Settings → "Add a fresh copy of X-Treme 2-Month". App updates never overwrite the user's copy.

### 4.6 Share / import / backup
- **Share routine**: produces `<Routine name>.gymdays`, handed to the Android share sheet (WhatsApp, Messenger, Drive…). Routine shares never include logged weights or history (planner's call — keeps friends' history clean); history moves only via full backup.
- **Import**: in-app "Import routine" (system file picker) — the reliable path; plus "Open with Gym Days" from file managers/chat apps where Android allows it. Shows a preview (name, days, exercise count, author name if present) before importing. Import always creates a **new** routine (never overwrites); name clash → "(2)" suffix.
- **Backup**: "Export full backup" (all routines, history, profile, custom photos) and "Restore backup" (replaces all data after explicit confirmation; offer to export current data first).

### 4.7 Profile & settings
- Local profile: display name, photo, body weight (with date history), height (optional), unit kg/lb, gym name (optional). Display name is optionally stamped into shared routines as "author".
- Settings: units, refresh exercise library, clear image cache, backup/restore, about/licenses/credits (Free Exercise DB, Open Exercise Illustrations, YouTube player library).
- Theme: follows system light/dark; accent colour inspired by the PDF's red.

### 4.8 First run
- Brief welcome → ask name + unit (skippable) → the built-in "X-Treme 2-Month" routine is pre-installed and active → Today screen.

## 5. Technical design (TRD)

### 5.1 Stack
- Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room, DataStore (preferences), Hilt (DI), Coil (images), kotlinx.serialization (JSON), kotlinx.coroutines/Flow, a small chart (custom Canvas or a permissively licensed library — builder's choice), `android-youtube-player` by PierfrancescoSoffritti (MIT) for in-app playback.
- minSdk 26; target/compile = latest stable SDK at build time.
- Gradle Kotlin DSL + version catalog. Single `app` module with packages: `data` (db, dao, repository, library, io), `domain` (models, use cases: week calc, prefill, import/export), `ui` (screens, components, theme), `di`.
- Architecture: MVVM — Compose screen ↔ ViewModel (StateFlow UI state) ↔ repositories ↔ Room/DataStore/files.
- applicationId: `com.gymdays.app` (builder may adjust before first release; never after).

### 5.2 Data model (Room)
IDs are UUID strings so routines can be shared/imported without collisions.

- `exercise` — id, source (`LIBRARY` | `CUSTOM` | `BUILTIN`), libraryId (Free Exercise DB id, nullable), name, equipmentNote, primaryMuscles, secondaryMuscles, equipment, instructions (list), cues (list), imageRefs (list: remote URL or local file path), videoUrl (nullable), videoStartSeconds (nullable), createdAt, updatedAt.
- `routine` — id, name, description, author (nullable), cycleWeeks, isActive, builtInKey (nullable, e.g. `xtreme-2-month`), createdAt, updatedAt.
- `routine_day` — id, routineId, position, name, focus.
- `routine_exercise` — id, dayId, exerciseId, position, sets, reps (int, nullable), repsText (nullable, e.g. "20 total"), note.
- `cycle` — id, routineId, index (1,2,…), startDate, weeks, endedAt (nullable).
- `session` — id, routineId, dayId, cycleId, date (LocalDate, ISO-8601 `YYYY-MM-DD`), startedAt, finishedAt (nullable, ISO-8601 instant), note.
- `session_entry` — id, sessionId, routineExerciseId (nullable if later deleted), exerciseId, exerciseNameSnapshot, done, weightKg (nullable), weightEntered (string as typed, e.g. "40", "BW", "Assist 25"), weightKind (`LOAD` | `BW` | `ASSIST` | `NONE`), note.
- `week_note` — cycleId, dayId (nullable = whole week), week, text.
- `body_weight_log` — date, kg.
- Profile scalar fields in DataStore.

Exercise identity (planner's call): `exercise` is the user's **global catalog** — one row per exercise, referenced by any number of routines. Pinning a video or editing a custom exercise applies everywhere it's used. Weight prefill and the exercise trend chart span all routines (same exercise = same strength). On import, an incoming exercise with a `libraryId` already present in the catalog reuses the existing row (incoming video only fills an empty video slot); any other incoming exercise is inserted as a new row with a fresh id.

Rules: deleting a routine cascades to its days, cycles, sessions, entries. Deleting an exercise from a routine keeps past `session_entry` rows (snapshot name). Room migrations required from v1 onward (no destructive migration in release builds).

### 5.3 Domain logic (unit-tested)
- Week index: `floor((date − cycle.startDate)/7) + 1`.
- Prefill: latest `session_entry` with same exerciseId (any routine) with a non-null weight; else empty.
- Next-up: day with oldest last-session date (never-done days first, by position).
- Grid cell: for (cycle, day, exercise, week) → entry from the latest session in that week.

### 5.4 Exercise library
- Bundle a snapshot of Free Exercise DB `dist/exercises.json` (~1 MB) in `assets/`; import into a separate read-only Room table `library_exercise` on first run with FTS for search.
- "Refresh library": download latest `exercises.json` from the project's GitHub raw URL over HTTPS, validate schema, replace table atomically. Failure leaves old data intact.
- Images: remote URLs under the Free Exercise DB repo (per-exercise folder, e.g. `0.jpg`/`1.jpg`; **builder must verify the exact raw URL pattern**). Fetched lazily by Coil with disk cache; the built-in routine's images are bundled in the APK so the starter routine is fully offline.
- Assisted pull-up image: Open Exercise Illustrations (CC0), bundled.
- Built-in routine seed (`assets/builtin/xtreme-2-month.json`): 19 exercises, names, sets×reps, equipment notes, cues, image mapping, and these YouTube video ids (extracted from the PDF's links; builder must map each to its exercise by reading the link's page/position in the PDF):
  3VcKaXpzqRo, 4O0tyU6pXJE, 8E4oWpi0RkA, DnV3R4vp3K0, IQshZlugVRs, KRN38chlkds, LY1V6UbRHFM, O2OxhEcpxmw, RgN216Cumtw, UFs6E3Ti1jg (t=569s), ZzNuKaKwCJA, eGjt4lk6g34, hhruLxo9yZU, jxctD6fL_FQ, lueEJGjTuPQ, mAgbXQdd4LM, wFj808u2HWU, xQNrFHEMhI4, zC3nLlEvin4.

Built-in routine (from the PDF; Day 1 ex. 1 confirmed by owner as Incline Machine Chest Press):
- Day 1 — Chest, shoulders & triceps: Incline Machine Chest Press 3×12; Incline Dumbbell Press 3×12; Pec Deck Fly 3×15; Machine Dips 3×10; High-to-Low Cable Fly 3×12; Overhead Press 3×12; Dumbbell Lateral Raise 4×10; Seated Triceps Dips 3×15; Rope Pushdown 3×12.
- Day 2 — Back, biceps & legs: Assisted Pull-Up 4×10; Lat Pulldown 3×15; Seated Cable Row 3×10; One-Arm Dumbbell Row 3×12; Preacher Curl 3×12; Barbell Curl 3×15; Hammer Curl 3×15; Back Squat 3×10; Walking Lunges 3×20; Lying Leg Curl 3×12.

### 5.5 `.gymdays` file format (v1)
- A ZIP archive, extension `.gymdays`.
  - `manifest.json`: `{ "format": "gymdays", "formatVersion": 1, "kind": "routine" | "backup", "appVersion": "1.0.0", "createdAt": "2026-01-01T10:00:00Z", "author": "Sample User" }` (author optional)
  - `routine.json` (kind=routine) or `backup.json` (kind=backup): routines → days → exercises (full exercise records, so the receiver doesn't need matching library state), optional logs.
  - `media/<uuid>.jpg`: custom photos only (library images travel as URLs).
- Readers reject `formatVersion` greater than supported with a friendly "update Gym Days" message; accept older versions via migration code.
- Export writes to app cache and shares via `FileProvider` content URI (no storage permission).

### 5.6 YouTube
- Accepted links: `youtube.com/watch?v=`, `youtu.be/`, `youtube.com/shorts/`, `m.youtube.com`; parse to an 11-char video id + optional start time; store canonical `https://www.youtube.com/watch?v=<id>[&t=Ns]`.
- In-app playback via `android-youtube-player` (YouTube IFrame player inside a WebView). If a video disallows embedding, show "Open in YouTube".
- "Find on YouTube" = `ACTION_VIEW` on `https://www.youtube.com/results?search_query=<urlencoded name + " proper form">`.
- Paste flow: read clipboard on button press only (Android 12+ shows a "pasted from clipboard" toast — expected).

### 5.7 Testing & CI
- Unit tests: week index, prefill, next-up, grid cell selection, YouTube URL parsing, import validation (good file, newer version, malformed JSON, zip-slip path, oversize, unknown fields), export→import round-trip equality.
- Room DAO tests (instrumented or Robolectric).
- Compose UI tests for: first run, log a session end-to-end, add library exercise to a routine, share→import round trip.
- GitHub Actions: on PR — build, unit tests, lint, ktlint/detekt. On tag `v*` — build signed release APK, attach to GitHub Release with SHA-256 checksum.
- Manual QA checklist on a real phone (airplane-mode "no signal at the gym" scenario).

## 6. App flow

```
First run → Welcome (name, unit) → Today
Today ─ pick day ─→ Session ─ tick/weight ─→ Finish → Today (day marked ✓)
          │              └─ › → Exercise guide (pictures, cues, video, pin video)
          └─ date ▾ → back-date
Routines → Routine detail → Edit day → Add exercise → Library search / Custom
         ├─ Share (.gymdays) → Android share sheet
         ├─ Import → file picker → Preview → New routine
         └─ Set active / Start new cycle
History → Grid (day, cycle) → cell → Session detail (edit)
        → Exercise detail (trend)
Profile → edit profile, units, body weight log
        → Settings: library refresh, cache, backup/restore, licenses
External: tap .gymdays in chat/file app → Gym Days import preview
```

## 7. Security & privacy

No server, no accounts, so the attack surface is: imported files, network fetches, the WebView player, and the release pipeline. **Import/export, WebView and file-handling code is security-sensitive and needs human review before merge.**

1. **Imported files are untrusted.**
   - Size limits: reject archive > 25 MB, total uncompressed > 60 MB, > 500 entries, any entry > 10 MB; compression-ratio cap (zip-bomb guard). Count bytes while streaming; don't trust ZIP headers.
   - Zip-slip: only accept entries `manifest.json`, `routine.json`, `backup.json`, `media/<uuid>.(jpg|png|webp)`; reject anything else, any `..`, absolute paths, or duplicates. Extract to a fresh private cache dir, never to shared storage.
   - Strict JSON parsing with schema validation; length caps on every string (names ≤ 100, notes ≤ 2 000, lists ≤ 200 items); numeric ranges (sets 1–20, reps 1–200, weight 0–1 000 kg).
   - Images decoded with bounds (downsample, max 4096 px) and re-encoded to JPEG on import (strips EXIF/GPS and malformed payloads).
   - URLs: only `https`. Video URLs must parse to a YouTube id (else dropped). Image URLs allowed only from an allowlist (Free Exercise DB and Open Exercise Illustrations raw hosts); others dropped.
   - Import is all-or-nothing in one DB transaction; never modifies existing routines. Restore-backup is the only replacing operation and requires explicit confirmation.
2. **Network**: HTTPS only (`usesCleartextTraffic=false`, network security config). No analytics, ads, crash reporters or trackers. Only permission: `INTERNET` (photos via system photo picker / camera intent — no storage or camera permission).
3. **WebView (YouTube player)**: only loads the player library's embed page; file and content access disabled; no extra JS interfaces; any other navigation opens in the external browser.
4. **Exports**: shared via `FileProvider` with temporary read grant; files written to cache and cleaned up. Weights excluded from routine shares by default. Custom photos re-encoded (EXIF stripped) when exported.
5. **Local data**: app-private storage. Android cloud auto-backup **disabled** (`allowBackup=false` + data-extraction rules) so personal data (body weight, history) leaves the phone only via explicit export.
6. **Exported components**: only the launcher activity and the import `VIEW` intent filter; incoming URIs are treated as untrusted (§7.1), read via `ContentResolver` only, never as file paths.
7. **Release integrity**: release keystore never committed; stored as GitHub Actions encrypted secrets; `.gitignore` covers `*.jks`, `*.keystore`, `local.properties`, `keystore.properties`. Release notes publish the APK SHA-256. README explains sideloading for friends.
8. **Repo hygiene**: no secrets, no personal data, no source photo/PDF of the gym sheet in the repo. Dependabot for dependency updates.

## 8. Delivery milestones

1. Repo + skeleton: Gradle, Compose, Hilt, Room, theme, navigation shell, CI build.
2. Data layer + built-in routine seed + domain logic with tests.
3. Today + Session (ticking, weights, finish, resume, back-date).
4. History grid + weekly notes + exercise trend + session edit.
5. Exercise guide + images + YouTube player + pin/paste video.
6. Library import, search, routine editor, custom exercises (camera/gallery).
7. `.gymdays` export/import + backup/restore (security review gate).
8. Profile, settings, licenses, first run, polish (light/dark; accessibility: TalkBack labels, 48 dp touch targets, font scaling).
9. Signed release v1.0.0 on GitHub Releases + install guide.

## 9. Left to the builder

Exact styling within Material 3 and the red accent; chart implementation (permissive license); FTS tokenizer; Gradle/AGP/Kotlin versions (latest stable at build time); file names inside packages; ktlint vs detekt; Robolectric vs instrumented DAO tests.

## 10. Decisions made by the planner (owner may override)

- Tick granularity is per exercise (owner said so); per-set logging out of scope.
- Weight stored canonically in kg plus the text as entered; `BW` and `Assist N` kinds.
- Cycle week computed from cycle start date; "latest session wins" in a grid cell.
- Import always creates a new routine; never merges routines (exercises with a known libraryId are reused from the catalog).
- Exercise catalog is global across routines; prefill and trends span routines.
- Routine shares never carry logged weights; only full backups carry history.
- Sessions log against the active routine only; cycles pause/continue by date across routine switches; back-dating before cycle start moves the start back.
- Built-in routine seeded once, fully editable; "add fresh copy" in Settings; never overwritten by updates.
- Android cloud backup disabled; explicit export is the only backup path.
- Library snapshot bundled + refresh from GitHub; built-in routine images bundled for offline use.
- applicationId `com.gymdays.app`; minSdk 26.
