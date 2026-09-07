# 📓 Habit Tracker - Development Log (DevLog)

A comprehensive record of architecture decisions, feature milestones, bug investigations, and technical changes for the **Habit Tracker** Android application.

---

## 📑 Table of Contents
1. [Active Sprint & Repository Hygiene (September 2026)](#active-sprint--repository-hygiene-september-2026)
2. [Version 1.1.2 / 1.1.1 - Gestures, Haptics & Stability Overhaul](#version-112--111---gestures-haptics--stability-overhaul-september-2026)
3. [Version 1.1.0 - In-App Updates, Auth Redesign & Onboarding](#version-110---in-app-updates-auth-redesign--onboarding-august-2026)
4. [Technical Deep-Dives & Architecture Patterns](#technical-deep-dives--architecture-patterns)
5. [Roadmap & Horizons](#roadmap--horizons)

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
