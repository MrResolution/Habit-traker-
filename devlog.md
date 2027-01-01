# 📓 Habit Tracker - Development Log (DevLog)

A comprehensive record of architecture decisions, feature milestones, bug investigations, and technical changes for the **Habit Tracker** Android application.

---

## 📑 Table of Contents
1. [Fox Celebrations (December 2026)](#fox-celebrations-december-2026)
2. [Active Sprint & Repository Hygiene (September 2026)](#active-sprint--repository-hygiene-september-2026)
3. [Version 1.1.2 / 1.1.1 - Gestures, Haptics & Stability Overhaul](#version-112--111---gestures-haptics--stability-overhaul-september-2026)
4. [Version 1.1.0 - In-App Updates, Auth Redesign & Onboarding](#version-110---in-app-updates-auth-redesign--onboarding-august-2026)
5. [Technical Deep-Dives & Architecture Patterns](#technical-deep-dives--architecture-patterns)
6. [Roadmap & Horizons](#roadmap--horizons)

---

## Fox Celebrations (December 2026)

- **What it is**: `FoxCelebrationOverlay` grows out of the completed card's bounds, plays one of eight clips, and shrinks back. `HabitActivity` picks the fox from a custom category, then the habit's name, then the built-in category.
- **Why video clips**: The references in `app-animations/fox-animations` are canvas programs. `node app-animations/render-app-clips.mjs` renders only their fox scene into `res/raw/fox_*.mp4`; the headline, points and streak are native Compose, so they show real values.
- **Encoding matters**: Clips are BT.601 without B-frames. With BT.709 and B-frames, the emulator's decoder showed broken blocks and a darker purple than the `#6D247F` around the clip.
- **Music, not effects**: `app-animations/fox-music.mjs` composes one short acoustic piece per fox, timed to its movements, and all eight share a rising three-note motif at the headline. The instruments are computed, so there are no samples to license. After changing a piece, run `node app-animations/render-app-clips.mjs --sound-only` to update the clips without re-rendering their pictures. The note for ticking a habit (`res/raw/task_check.wav`) is the piece called `tick` in the same file.
- **What a toggle reports**: `toggleHabitCompletion` returns a `HabitToggle` with the saved habit, its previous streak and whether the day is now complete, so the fox can show real numbers. Both streaks count from the real current day.

### Interactive cards

- **Goal**: `HabitGoal` reads unit and amount from the habit's name or description, else a usual amount. `Habit.goalAmount` overrides it (`PLAIN` = the ordinary card). A built-in category alone never gives a habit an interactive card.
- **Progress**: one `habit_progress` row per habit and day. Whether a day counts is still decided by `habit_logs` alone, so streaks, scores and widgets did not change. The last 14 days are part of the cloud backup.
- **Timers** are a start time in the database, not a running service. A card on screen finishes its own timer; otherwise `HabitTimerReceiver` does, two seconds later. Nights count for the day of waking up.
- **The running timer outside the app**: `LiveTimerNotification` is an ordinary notification that asks to be promoted to a Live Update (Android 16+). The system counts down by itself, so there is no service. Its bar moves when a part of the goal begins, by an alarm that does not wake the phone. `HabitTimerReceiver.start` and `cancel` are the only places that show and remove it. Moving the bar never brings back one that was swiped away. Its channel makes no sound but has the default importance: Android hides silent ones on the lock screen.
- **Database version 6** has a real migration. The blanket `fallbackToDestructiveMigration()` is gone: a missing migration now fails loudly instead of erasing habits. Installing an older build (version 5) over this one would still erase the local data.
- **Drawing**: `CardScenes.kt` follows the Today screens in `docs/animation-references`, in dp and without images.

---

## Today Screen (December 2026)

- **`TodayTab.kt`** draws it and `TodayPlan` decides what is open, done and next, and how full each day of the week was. Habits do not count on days before they were created.
- **Order**: by the first reminder of the day, then habits without one, sleep last. It does not depend on progress, so a card never jumps away while it is being tapped.
- **Settling**: A habit that was just finished stays a card until the fox is gone and a second has passed (`settledIds`), then moves to the Done rows. An opened row is the same `ActivityCard`, so undoing works in one place.
- **Perfect day**: `HeaderSection` still holds the hold-to-celebrate effect; Today gives it the fox as its resting content.

---

## Insights, Board, Settings and New Habit (December 2026)

- **Design**: The canvas "Habit Tracker onboarding directions", pages Insights, Board, Settings and New habit.
- **Pages over the tabs**: `MainDashboard` keeps a list of open pages (`"new"`, `"points"`, `"habit:3"`, `"edit:3"`). The last one is shown and the back button closes it. `SubPage` in `Parts.kt` is their frame.
- **Numbers**: `Insights.kt` has no Android code. A running week is compared with the same weekdays of the week before. Weekly habits miss no single day. `OpenToday` runs the real scoring twice, because finishing a habit is worth more than its base points.
- **Old members**: Versions up to 1.1.2 put everybody on the leaderboard. When the own entry is found although the choice says no, the choice is corrected to yes. Leaving needs the `allow delete` rule to be deployed.
- **Rank animation**: A row moves by `RowHeight + RowSpace` per rank. Change the row's look and these two must still match it.
- **Not built yet**: Saving and restoring a copy, the time of the last backup, changing the password, and deleting the account. They need more than a screen, so Settings does not show them.
- **Known**: Reminders of weekly habits come every day, and the page says so.
- **Looking at them without a phone**: `./gradlew testDebugUnitTest --tests '*TabsTest' -Proborazzi.test.record=true` draws them into `app/build/outputs/roborazzi/tabs_*.png`, the leaderboard with made-up people.

---

## Onboarding (December 2026)

- **Flow**: `OnboardingScreen` holds the steps; `AppRoot` holds which step it is, because signing in half-way swaps the screens around it. Habits to start with are in `StarterHabit`.
- **Guests**: Habits made without an account are owned by `GuestData.OWNER`. On sign-in the account's backup is loaded first and the guest's habits are merged into it (`GuestData.mergedInto`). The owner only changes once that worked, so a failed or interrupted sign-in is simply repeated and can never overwrite a backup.
- **Leaderboard**: Opt-in. Leaving deletes the entry, which needs the `allow delete` rule in `firestore.rules` to be deployed.
- **Leaderboard listener**: It is started again for every signed-in user. One that was started signed out is refused by the rules and never recovers.
- **`res/raw/keep.xml`** keeps the avatar layers in release builds. They are looked up by name, so the resource shrinker removed them.
- **Fox pictures**: `node app-animations/render-poses.mjs` draws them from the code of the fox clips. `fox_pose_*` is trimmed, for small places. `fox_large_*` is for the onboarding, and has the fox in its middle rather than the fox with its tail.
- **Unit tests need Java 21**: Robolectric cannot run Android 16 or 17 on Java 17. Tests that depend on the Android version run on 14 and 17.

---

## Active Sprint & Repository Hygiene (September 2026)

### Git Hygiene & Agent Metadata Decoupling
- **Excluded AI Tooling from VCS**:
  - Updated `.gitignore` to explicitly ignore `.agents/`, `.gemini/`, `.asw/`, `skills-lock.json`, and `metadata.json`.
  - Removed local agent skill directories and metadata files from git index tracking (`git rm -r --cached`) so external AI assistance configurations never pollute production app repositories.
- **Documentation Overhaul**:
  - Rewrote [README.md](README.md) to showcase the full Jetpack Compose architecture, hardware haptics engine, exact alarm scheduling, and in-app avatar systems.
  - Standardized [devlog.md](devlog.md) into an engineering-first development log.

---

## Version 1.1.2 / 1.1.1 - Gestures, Haptics & Stability Overhaul (September 2026)

### 📳 Gestures & Card Interactivity
- **Swipe-to-Delete with Confirmation Safeguard**:
  - Cleaned up static red trash icon buttons from card headers in Habit Settings (`ManageTab`) for a minimal, modern card look.
  - Implemented `SwipeToDismissBox` with **Swipe Left (`EndToStart`)** revealing a full-bleed red deletion banner.
  - Bound deletion to `DeleteHabitDialog`, requiring users to manually type the exact habit name before confirming deletion, eliminating accidental data loss.
- **Tap & Swipe-to-Edit Reminders**:
  - Replaced small pencil edit icons with interactive row taps.
  - Added **Swipe Right (`StartToEnd`)** with a teal action reveal banner to trigger the reminder time picker dialog instantly.
- **Streamlined Today Tab**:
  - Removed destructive options from cards in `TodayTab` so the daily view stays purely execution-focused.

### ⚡ Triple-Layer Hardware Haptics Engine (`rememberHapticTrigger`)
- **Multi-Level Tactile Synthesis**:
  - Layer 1: Physical hardware motor vibration via `Vibrator` / `VibrationEffect` with fallback timings across SDK levels.
  - Layer 2: Android System View haptics (`isHapticFeedbackEnabled = true` + `HapticFeedbackConstants.KEYBOARD_TAP`).
  - Layer 3: Jetpack Compose `LocalHapticFeedback` for framework-native consistency.
- **Interaction Mapping**:
  - Navigation tab switches (Today, Insights, Board, Settings).
  - Gesture thresholds (swipe left / right activations).
  - Settings switches, sound effect toggles, and modal confirmations.
  - Specifically excluded haptic vibrations on Cancel buttons in dialogs for optimal user ergonomics.

### 🧮 Streak Engine & Leaderboard Calculations
- **Multi-Day Inactivity Streak Freeze (`refreshAllHabitStreaks`)**:
  - Resolved an issue where missed days continuously updated streaks in the background. Streaks are now frozen upon inactivity and reset to zero only when the habit is explicitly engaged with.
- **Profile Header Day Streak Normalization**:
  - Fixed an issue where checking multiple habits on a single calendar day multiplied the header day streak counter. Normalized header streaks to represent the maximum consecutive streak across all active habits.
- **Screen Time Codebase Deprecation**:
  - Stripped legacy background screen time tracking to conserve battery and eliminate unnecessary background polling.

### 🏆 Leaderboard Polish & In-App Avatars
- **Rank Promotion Animation**:
  - Built a dynamic translation animation when a user climbs ranks after checking in habits.
  - Introduced a full-screen monochrome 3-dot loading transition before promotion triggers to eliminate layout flicker.
- **In-App Avatar System (`av1`–`av9`)**:
  - Replaced third-party Google account profile pictures with local, themed avatars.
  - Integrated `avatarIndex` into `CloudBackup` and Firestore documents for seamless cross-device synchronization.

### ⏰ Zero-Delay Exact Alarm Engine
- **Alarm Clock Precision (`setAlarmClock`)**:
  - Migrated reminder alarms from `setExactAndAllowWhileIdle()` to `AlarmManager.setAlarmClock()`.
  - Bypasses aggressive OEM background process killers, Android Doze mode, and app standby buckets to ensure zero-minute delay at scheduled check-in times.
  - Zeroed out `Calendar.MILLISECOND` to avoid minute-boundary misalignment.
  - **Permission (December 2026)**: On Android 14+ new installs were not allowed exact alarms, so reminders came up to an hour late. The app now declares `USE_EXACT_ALARM`, which is granted on installation. Google Play accepts it only for alarm, timer and calendar apps, so review it before publishing there.
- **Smart Notification Suite**:
  - **"It's Do All!" Milestone**: Fires immediately when 100% of daily habits are checked off.
  - **8:30 PM Incomplete Activities Reminder**: Evaluates remaining tasks at 8:30 PM and notifies the user of unfinished habits (silent if all tasks are complete).
  - **Sunday 5:00 PM Standings**: Delivers a weekly performance and leaderboard summary.
  - Enforced a strict **Zero-Emoji clean text policy** across all system notification channels.

### 🐛 Critical Bug Fixes & Agent Swarm Audit
- **Crash Prevention**:
  - *Widget Navigation*: Replaced hardcoded package references with dynamic `context.packageName` in `HabitProgressWidget` and `QuickCheckInWidget` to resolve `ActivityNotFoundException`.
  - *Database Concurrency*: Added double-checked locking to `AppDatabase.getDatabase` to prevent SQLite singleton race conditions under concurrent async coroutines.
  - *Network on Main Thread*: Enforced `Dispatchers.IO` wrapping on Retrofit in-app update checks in `MainActivity`.
  - *Room Schema Versioning*: Bumped database version to `5` with date index migrations on `habit_logs`.
- **Data Integrity**:
  - *Scoring Engine Validation*: Guarded base points and consistency multipliers with strict `isCompleted == true` checks to prevent uncompleted logs from generating points.
  - *Atomic Cloud Restores*: Wrapped `HabitRepository.restoreData()` in `database.withTransaction` to eliminate partial data writes during network interruptions.
  - *Coroutines Lifecycle*: Added explicit `CancellationException` rethrowing across all Repository and ViewModel coroutine catch blocks.

---

## Version 1.1.0 - In-App Updates, Auth Redesign & Onboarding (August 2026)

### 🚀 Features & Infrastructure
- **Self-Hosted In-App Updates**:
  - Configured Firebase Hosting (`public/version.json`) linked to GitHub Release APKs.
  - Implemented `ApkDownloader` with `DownloadManager` and `FileProvider` for seamless background downloads and installation prompts.
- **Streamlined Onboarding Flow**:
  - Introduced post-signup profession selection and tailored starter habits.
  - Stored onboarding completion states in Firestore to avoid repeating onboarding after app reinstalls.
- **Modern Auth Bottom Sheet**:
  - Migrated authentication screens to a sleek bottom-sheet modal.
  - Implemented custom hand-drawn vector fox illustrations with dedicated Light Mode auth styling.

---

## Technical Deep-Dives & Architecture Patterns

### 1. ScoringEngine Algorithm
The app computes habit points using a compound formula based on frequency and consistency:
$$\text{Total Points} = \sum (\text{Base Points} \times \text{Consistency Multiplier}) + \text{Perfect Day Bonus}$$
- **Base Points**: Awarded for every completed habit log (`isCompleted == true`).
- **Consistency Multiplier**: Scales dynamically with active consecutive streak milestones (3-day, 7-day, 14-day, 30-day, 100-day thresholds).
- **Perfect Day Bonus**: Flat score booster granted when 100% of habits scheduled for that day are logged.

### 2. Dual-Layer Storage (Offline-First)
```mermaid
graph TD
    UI[Jetpack Compose UI] --> VM[HabitViewModel]
    VM --> Repo[HabitRepository]
    Repo --> Room[(Local Room SQLite)]
    Repo --> FS[(Cloud Firestore)]
    Room --> Flow[Kotlin StateFlow]
    Flow --> UI
```
- Reads are 100% local from Room SQLite, providing instant sub-millisecond rendering and offline capability.
- Writes update Room immediately and fire an asynchronous sync worker to Firestore when network connectivity is available.

---

## Roadmap & Horizons

- [ ] **Interactive Consistency Heatmap**: Long-press on past calendar dates to inspect completed habits and historical timestamps.
- [ ] **Export & Import Engine**: JSON and CSV export/import for user-owned habit backup files.
- [ ] **Dark Mode / Dynamic Color Palette**: Material You dynamic theming leveraging Android 12+ wallpaper colors.
- [ ] **Smart AI Habit Milestones**: Tailored recommendations based on historical completion drop-off curves.
