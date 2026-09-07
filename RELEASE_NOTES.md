# Habit Tracker - Release Notes

Welcome to the **Habit Tracker** release notes. This document details all user-facing changes, features, UX improvements, and bug fixes introduced in recent releases.

---

## 🚀 Version 1.1.1 (Latest) - *September 2026*

### ✨ New Features & Gestures
* **Clean Habit Settings Cards**:
  * Removed static trash icons from card headers in Habit Settings for a cleaner visual interface.
  * Introduced **Swipe Left to Delete** (`EndToStart`) with a vibrant red action reveal.
  * Added **Safety Confirmation Dialog**: Swiping left requires typing the exact habit name to confirm deletion.
* **Intuitive Reminder Editing**:
  * Removed the pencil edit icon from the daily reminder section.
  * Added **Tap-to-Edit**: Tapping anywhere on the daily reminder time text row opens the time picker dialog.
  * Added **Swipe Right to Edit** (`StartToEnd`) with a teal action reveal banner for fast reminder scheduling.
* **Streamlined Today View**:
  * Removed habit deletion options from the Today tab cards to prevent accidental deletions while completing daily tasks.

### 📳 Hardware Haptics Engine (`rememberHapticTrigger`)
* **Triple-Layer Tactile Feedback**:
  * Combines physical Android hardware motor vibration (`Vibrator` with `VIBRATE` permission), Android View haptics (`KEYBOARD_TAP` with `isHapticFeedbackEnabled`), and Jetpack Compose `LocalHapticFeedback`.
* **Interactions Enriched**:
  * Physical haptic pulse on switching bottom navigation tabs (**Today**, **Insights**, **Board**, **Settings**).
  * Tactile feedback on habit card swipe gestures (left for delete, right for reminder edit).
  * Haptics on theme selection, sound effect switches, notification toggles, and time picker dialogs.
  * *Tuned UX*: Disabled haptics on dialog Cancel buttons for an unobtrusive editing experience.

### 🐛 Bug Fixes & Calculations
* **Streak Calculation & Freeze**:
  * Fixed multi-day inactivity logic so missed check-ins freeze the streak and reset to zero only when the habit is clicked or checked.
* **Profile Header Day Streak Display**:
  * Fixed an issue where checking off multiple tasks in a single day incremented the header total streak counter by multiple days. Header streak now accurately reflects the maximum daily habit streak.
* **Screen Time Feature Removal**:
  * Removed legacy screen time tracking code to streamline app performance and focus on habit consistency.

---

## 📦 Version 1.1.0 - *August 2026*

### 🚀 Highlights
* **In-App Updates**: Integrated self-hosted update system linked with GitHub Releases and Firebase Hosting.
* **Onboarding Flow**: Added post-login onboarding with profession selections and curated habit suggestions.
* **Redesigned Auth UI**: Modernized login experience with flat vector avatars and bottom-sheet layout.
* **Smart Notification System**: Zero-emoji clean notifications, exact-time alarms (`AlarmManager.setAlarmClock()`), and 100% completion celebrations ("It's Do All!").

---

Thank you for using Habit Tracker!
