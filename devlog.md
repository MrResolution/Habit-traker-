# Habit Tracker - Development Log

This document tracks the progress, recent updates, and future roadmap for the Habit Tracker application.

## Recent Progress & Updates (September 2026)

### 📳 Gestures, Clean Cards & Hardware Haptics Engine (v1.1.1)
- **Clean Habit Settings Cards & Interactive Swipe Gestures**:
  - **Header Cleanup:** Removed static red trash icon buttons from card headers in Habit Settings (`ManageTab`) for a clean, minimalist card aesthetic.
  - **Swipe Left to Delete (`EndToStart`):** Wrapped habit cards in `SwipeToDismissBox` with a red background reveal ("Swipe to delete" + trash icon).
  - **Name Typing Deletion Safeguard (`DeleteHabitDialog`):** Swiping left triggers a safety confirmation dialog requiring users to type the exact habit name to confirm deletion.
  - **Pencil Icon Removal & Intuitive Reminder Editing:** Removed the edit pencil icon from the daily reminder line. Made the reminder time text row directly clickable and enabled **Swipe Right to Edit (`StartToEnd`)** with a teal action reveal banner to open the reminder time editor dialog.
  - **Today View Card Streamlining:** Removed habit deletion options from cards in the Today section (`TodayTab`) so users can focus on daily completion without accidental deletions.
- **Triple-Layer Hardware Haptics Engine (`rememberHapticTrigger`)**:
  - **Multi-Layer Tactile Integration:** Built a unified haptics engine combining physical Android hardware motor vibration (`Vibrator` / `VibrationEffect` with `VIBRATE` permission), Android System View haptics (`isHapticFeedbackEnabled = true` + `KEYBOARD_TAP`), and Jetpack Compose `LocalHapticFeedback`.
  - **Comprehensive Physical Feedback:** Applied tactile vibration across bottom navigation section switching (Today, Insights, Board, Settings), habit card swipe left/right gestures, reminder time clicks, theme mode selections, sound effect toggles, and dialog buttons.
  - **Unobtrusive Tuning:** Explicitly disabled haptic feedback on Cancel buttons in reminder dialogs per user preference.

### 🧮 Streak Engine & Scoreboard Calculation Fixes
- **Multi-Day Inactivity Streak Freeze (`refreshAllHabitStreaks`)**: Fixed streak logic so when a user is inactive for multiple days, the streak is frozen and updates/resets to zero only when the habit is clicked or checked in.
- **Profile Header Total Streak Accuracy**: Fixed an issue where checking off multiple habits in a single day artificially incremented the profile header day streak by multiple days. Standardized profile header streak to compute the maximum streak across habits instead of summing individual habit streaks.
- **Screen Time Codebase Cleanup**: Deprecated legacy screen time metrics and UI components to optimize runtime performance.

### 🏆 Leaderboard Polish & In-App Selected Avatars
- **Smooth Rank Promotion Animation & Loading Screen**:
  - **Fixed-Position Promotion Glide:** Added a smooth card translation animation when a user climbs leaderboard ranks after clearing daily habits.
  - **Monochrome 3-Dot Loading Screen:** Enforced a full-screen, minimalist monochrome 3-dot loading transition prior to promotion animation to guarantee layout stability.
  - **Clean Card Design:** Removed level badges and `PROMOTED!` highlights from public leaderboard cards; level title & progress are now reserved for the Score Breakdown bottom sheet.
- **In-App Selected Avatar System & Cloud Sync**:
  - **Leaderboard In-App Avatar Display:** Updated `PodiumItem`, `LeaderboardCard`, and `ScoreBreakdownSheet` to display in-app selected avatars (`av1` to `av9`), completely replacing external Google account profile pictures.
  - **Cloud Avatar Persistence:** Added `avatarIndex` to `CloudBackup` and Firestore user/leaderboard documents so selected avatars seamlessly back up and restore across devices.
- **Auth Screen Fox Hero Layout Fine-Tuning**:
  - **Peekaboo Hero Avatar Tuning:** Fine-tuned the Login / Signup hero fox head in `AuthScreens.kt` with +25% scaling, custom Y-offset (`67dp`), and seamless purple background (`0xFF6E287E`) for a crisp peekaboo presentation over the login sheet.

### 🚀 New Features & Enhancements
- **Smart Notification System Overhaul**:
  - **Centralized Notification Helper (`NotificationHelper.kt`):** Created a standardized notification manager for channel creation and posting logic, enforcing a strict **Zero-Emoji** clean text policy across all notifications.
  - **"It's Do All!" Celebration Notification:** Automatically detects when a user completes 100% of their daily habits for the day and fires an achievement notification (*"It's Do All! Perfect Day Achieved: You completed all habits today"*).
  - **Incomplete Activities Evening Reminder:** Implemented a daily 8:30 PM background receiver (`IncompleteHabitsReceiver`) via `AlarmManager` that evaluates remaining daily habits and lists uncompleted activity titles (*"Incomplete Activities Reminder: You have 2 habits remaining today..."*). Stays silent if all daily goals are finished.
  - **Leaderboard Rank Shift & Weekly Standing Reminders:** Added real-time notification alerts when a user's position changes on the global leaderboard (*"Leaderboard Update: You climbed to rank #2..."*) and a weekly Sunday 5:00 PM summary (`LeaderboardReminderReceiver`).
- **Zero-Delay Alarm Precision (`setAlarmClock`):** Replaced `setExactAndAllowWhileIdle()` with `AlarmManager.setAlarmClock()` across all notification receivers. Bypasses Android Doze mode, app standby buckets, and OEM battery saver batching to fire exact-time alarms (e.g., 4:33 PM) with zero delay. Reset `Calendar.MILLISECOND` to `0` for zero-offset minute boundary alignment.
- **Notification Visual Polish:** Added `largeIcon` bitmap decoding (`app_logo`) and custom `ic_notification` small icons for rich system notification presentation.

### 🐛 Bug Fixes & Code Audit (Agent Swarm Fix Suite)
- **Critical Crash Prevention:**
  - **Widget Package Names:** Replaced hardcoded package names in `HabitProgressWidget` & `QuickCheckInWidget` with dynamic `context.packageName` to fix `ActivityNotFoundException` widget tap crashes.
  - **AppDatabase Race Condition:** Added double-checked locking to `AppDatabase.getDatabase` to prevent duplicate database instances under concurrent access.
  - **Main Thread Network Operations:** Wrapped Retrofit updater initialization and `getUpdateInfo()` in `withContext(Dispatchers.IO)` in `MainActivity` to eliminate `NetworkOnMainThreadException`.
  - **Room Database Schema Version:** Bumped Room database version from `4` to `5` in `AppDatabase` to accommodate the new `date` index on `habit_logs`, resolving startup `IllegalStateException` schema mismatch crashes.
- **Data Integrity & Scoring Logic:**
  - **ScoringEngine Filtering:** Filtered base points, consistency multiplier, and perfect day bonus by `isCompleted == true` to prevent uncompleted logs from inflating scores and streaks.
  - **Transactional Cloud Restore:** Wrapped `HabitRepository.restoreData()` in `database.withTransaction` to prevent partial data wipes during interrupted cloud restores.
  - **`lastCompletedDate` Regression:** Enforced strict date comparison in `toggleHabitCompletion` so checking in for a past date no longer regresses `lastCompletedDate` backward.
  - **Weekly Habit Streaks:** Refactored weekly habit streak logic to evaluate 7-day window buckets and fixed `bestStreak` comparisons.
- **Receivers & Lifecycle Robustness:**
  - **FCM Token Caching:** Always cache FCM tokens in `SharedPreferences` regardless of sign-in state and used `SetOptions.merge()` for Firestore writes.
  - **Snooze Alarm Reschedule:** Removed `timeStr` from snooze alarm intents to prevent snoozed notifications from triggering daily alarm recalculations.
  - **PendingIntent Request Codes:** Widened request code offset scheme (`habitId * 1000`) and assigned dedicated offsets (`+997`, `+998`, `+999`) to prevent PendingIntent key collisions for Habit ID 0.
  - **CancellationException Handling:** Added `if (e is CancellationException) throw e` to generic catch blocks across ViewModels and Repositories.
  - **Rotation State Loss:** Changed `remember` to `rememberSaveable` in `OnboardingScreen` for starter habit selection.
- **Security:**
  - Enforced `https://` URL validation in `ApkDownloader` before enqueueing APK updates.

---

## Recent Progress & Updates (August 2026)

### 🚀 New Features & Enhancements
- **In-App Updates & Hosting:** Implemented a self-hosted in-app update feature. Set up Firebase Hosting to serve the live GitHub Release APK and `version.json`. Bumped version to `v1.1.0`.
- **Onboarding Experience:** 
  - Added a post-login onboarding flow tailored with profession and curated habit suggestions.
  - Synchronized onboarding completion status with Firestore to ensure persistence across reinstalls.
  - Removed the gender selection step for a more streamlined experience.
- **Login Experience Redesign:** 
  - Redesigned Auth UI utilizing a bottom sheet.
  - Replaced 3D illustrations with custom flat vector, hand-drawn avatars matching the app's art style.
  - Forced Light Mode exclusively for the login screen.
- **Frequent Reminders:** Added the capability to receive frequent reminders for habits throughout the day.
- **Notification Improvements:** 
  - Improved custom notification layout and typography.
  - Replaced the generic alarm icon with the app's launcher icon for better brand recognition.

### 🐛 Bug Fixes & UI Polish
- **Selected Cards UI Glitches:** Fixed grey shadow and double-border glitches on selected cards by replacing Material Card with a flat Row, removing elevation, and clipping ripple effects.
- **Chart Rendering:** Fixed a chart overlap issue by making the Canvas padding density-aware.
- **Notifications:** Resolved an issue with custom notification remote views that caused the app icon to appear squished in a collapsed state. Fixed unresolved reference to `custom_notification` in FCMService.
- **Compose State:** Fixed a composable invocation error by hoisting `animateFloatAsState`.
- **Input Validation:** Fixed an hour input validation glitch in the habit creation dialog.
- **Text Fields:** Corrected indentation so `CustomTextField` is properly nested inside the Box scope.

---

## 🗺️ Roadmap & Planned Features

* **Consistency Map Interactivity:** Add a feature to long-press on the consistency map to reveal the specific date.
* **Home Screen Widgets:** Implement Android widgets (checklist, consistency graph) for quick access and tracking.
* **Smart Reward System (AI Automation):** 
  - Animation for 100% completion (clickable to reveal a random reward).
  - Use AI to identify and suggest the right type of rewards based on mapped habits.
* **Intelligent Notifications:** Enhance the notification system to remind users of incomplete habit tasks during their peak screen time (utilizing screen time data).
* **Extreme Commitment Feature:** Introduce a "commit" function where users sign up for a task with high stakes to feel the weight of not completing it.
* **Leaderboard Expansion:** Allow users to tap on a peer's ID in the leaderboard to view their complete public stats.
* **Punctuality Metric:** Build a system to measure and reward punctuality in habit completion.
* **Score Math Upgrade:** Incorporate screen time metrics into the overall scoring algorithm.
