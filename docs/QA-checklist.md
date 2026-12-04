# Gym Days manual QA

Use a disposable test profile and synthetic workout data for these checks.

- [x] Enable airplane mode after onboarding. Open a day, tick an exercise, enter a weight and finish. Confirm the session appears in History while offline.
- [x] Kill the app mid-session and reopen the same day and date. Confirm the checked exercises, weight and notes survived.
- [x] Log 40 kg, then switch to LB in Settings. Confirm History shows 88 lb and switching back shows 40 kg.
- [x] Import the same routine file twice. Confirm both copies appear with distinct names and the original remains available.
- [x] Rename an unrelated ZIP to `.gymdays` and try importing it. Confirm the preview rejects it and existing routines and sessions are intact.
- [x] Open a guide with an embed-disabled YouTube video. Confirm the fallback opens that video externally.
- [x] Log a workout before the cycle start. Confirm its date appears in week one and check the updated positions of later workouts.
- [x] Share a routine from its Options menu. Choose a receiving app in the real Android share sheet and confirm the received file has the `.gymdays` extension.
- [x] Open the received file from Files or WhatsApp using **Open with Gym Days**. Confirm its routine preview appears.
- [x] Use the in-app file picker to select a routine file. Confirm the selected routine appears in the import preview.
- [x] Export a full backup from Settings, change the synthetic profile and workout data, then pick that backup and confirm restore. Verify the profile, photo, routine, workout history and weight log match the backup.

## In-app updates

- [ ] In Settings > About, tap **Check for updates** on the latest build. Confirm the **You're up to date** dialog shows the installed version and **OK** dismisses it. Repeat offline and confirm the error dialog offers **Retry** and **Close**.
- [ ] On an older build signed with the same key as a newer test release, confirm the **Update available** dialog shows the new version and scrollable release notes on a compact phone. Tap **Later** to dismiss it, then check again. Rotate while checking and downloading and confirm the state persists.
- [ ] Tap outside the download dialog and confirm it stays open. Tap **Cancel** after progress starts, then retry. Confirm cancellation returns to the available update dialog and no partial APK appears in the update cache.
- [ ] With synthetic release responses, verify a missing APK or checksum shows **No installable update found** in an error dialog. Try a malformed checksum and a mismatched APK. Confirm each is rejected before the installer can open.
- [ ] With `REQUEST_INSTALL_PACKAGES` approval disabled for Gym Days, verify **Install update** shows the permission explanation and opens Android’s settings for Gym Days. After granting approval, return and tap **Install update** to open the installer. Cancel once, then confirm the installation on retry. Check that the app version changes and the synthetic workout data survives.

## Visual pass: UI redesign

Reference phone is a Pixel 10 (about 411 x 922 dp, 1080 x 2400 at 420 dpi). Checked items below were run on that size: a tablet with its display overridden to 1080 x 2424 at 420 dpi (dark and light, font scale 1.5), plus the API 35 emulator for the instrumented suite. Unchecked items still need a person on the real phone.

- [x] Instrumented suite (`./gradlew connectedDebugAndroidTest`, 17 tests) passes on the API 35 emulator with no test edits.
- [x] Today, Session, Routines, History grid, Profile in dark: lime appears only on the primary button, the active nav item, the progress bar and selected chips.
- [x] Today, Session, Profile in light: text and buttons use the olive primary; no lime text on light surfaces.
- [x] Font scale 1.5 on Session: names wrap inside cards, nothing is clipped, `Finish workout` stays pinned and visible.
- [ ] Rotate Today and Session on a phone; confirm the selected tab, scroll position and typed notes stay.
- [ ] Open Settings, Licenses, Import preview (routine and backup), Guide with a video, Custom exercise and the weight sheet in light and dark; confirm no clipped text or low-contrast text.
- [ ] Turn on TalkBack: the done toggle announces its state, icon-only buttons are labelled, History grid cells read their descriptions.
- [ ] Open the keyboard in a Session note: the field and `Finish workout` are not hidden by the keyboard or gesture bar.
- [ ] Switch system dark/light while the app is open; confirm every screen follows without a restart.
- [ ] Run the app on a tablet: navigation rail shows from 600 dp wide and content stays centred.
