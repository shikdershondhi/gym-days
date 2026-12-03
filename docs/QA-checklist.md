# Gym Days manual QA

Use a disposable test profile and synthetic workout data for these checks.

- [ ] Enable airplane mode after onboarding. Open a day, tick an exercise, enter a weight and finish. Confirm the session appears in History while offline.
- [ ] Kill the app mid-session and reopen the same day and date. Confirm the checked exercises, weight and notes survived.
- [ ] Log 40 kg, then switch to LB in Settings. Confirm History shows 88 lb and switching back shows 40 kg.
- [ ] Import the same routine file twice. Confirm both copies appear with distinct names and the original remains available.
- [ ] Rename an unrelated ZIP to `.gymdays` and try importing it. Confirm the preview rejects it and existing routines and sessions are intact.
- [ ] Open a guide with an embed-disabled YouTube video. Confirm the fallback opens that video externally.
- [ ] Log a workout before the cycle start. Confirm its date appears in week one and check the updated positions of later workouts.
- [ ] Share a routine from its Options menu. Choose a receiving app in the real Android share sheet and confirm the received file has the `.gymdays` extension.
- [ ] Open the received file from Files or WhatsApp using **Open with Gym Days**. Confirm its routine preview appears.
- [ ] Use the in-app file picker to select a routine file. Confirm the selected routine appears in the import preview.
- [ ] Export a full backup from Settings, change the synthetic profile and workout data, then pick that backup and confirm restore. Verify the profile, photo, routine, workout history and weight log match the backup.
