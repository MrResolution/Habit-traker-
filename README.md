# 🦊 Habit Tracker

A modern, high-performance, and offline-first Android habit tracking application built with **Kotlin** and **Jetpack Compose**. Designed for focus and consistency, Habit Tracker blends tactile hardware haptics, exact-time alarms, global leaderboards, and seamless cloud synchronization into an intuitive, distraction-free experience.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0+-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-36-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Firebase](https://img.shields.io/badge/Backend-Firebase-FFCA28?logo=firebase&logoColor=black)](https://firebase.google.com/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

---

## 🌟 Key Features

### 📳 Interactive Gestures & Hardware Haptics
- **Intuitive Card Swipes**:
  - **Swipe Left to Delete (`EndToStart`)**: Clean habit cards reveal a bold deletion prompt with a safety confirmation dialog requiring the user to type the exact habit name.
  - **Swipe Right to Edit (`StartToEnd`) & Tap-to-Edit**: Swipe or tap any reminder row to open the daily reminder scheduler immediately.
- **Triple-Layer Haptics Engine (`rememberHapticTrigger`)**:
  - Unifies physical Android motor vibration (`Vibrator` / `VibrationEffect`), Android View haptics (`KEYBOARD_TAP`), and Jetpack Compose `LocalHapticFeedback`.
  - Crisp, tactile feedback across navigation tab changes, card swipes, dialog buttons, and theme toggles.

### 🧩 Interactive Habit Cards
Habits that are done bit by bit get their own card: a bottle to empty glass by glass, a barbell to load set by set, a book, a running track, a breathing timer, a study desk and a night sky. The goal comes from the habit's name and can be changed.

### 🦊 Fox Celebrations
- **Eight full-screen foxes**: Completing a habit plays a fox acting it out (water, gym, meditation, reading, running, sleep, study, or a victory dance), with the points earned and the new streak.
- **Skippable and optional**: Tap to skip, or turn it off in Settings.

### ⏰ Exact-Time Reminders & Smart Notifications
- **Zero-Delay Alarm Engine**: Uses `AlarmManager.setAlarmClock()` to guarantee alarms fire precisely on the minute, bypassing OEM battery optimization, app standby buckets, and Android Doze mode.
- **"It's Do All!" Celebration**: Automatically detects 100% daily completion and delivers an immediate milestone alert.
- **Evening Incomplete Habits Reminder**: Daily 8:30 PM reminder listing unfinished habits for the day (stays silent if all tasks are complete).
- **Leaderboard Standing Alerts**: Real-time rank changes and a weekly Sunday 5:00 PM summary.
- **Professional Notification Tone**: Enforces a strict, clean copy policy with custom system icons.

### 🏆 Global Leaderboard & Avatars
- **Promotion Animations & Stable Transitions**: Smooth rank climbing animations paired with a minimalist monochrome 3-dot loading transition for guaranteed visual stability.
- **In-App Avatar System**: Choose from curated in-app avatars (`av1`–`av9`) synced across devices, prioritizing user privacy over external profile pictures.
- **Transparent Scoring Engine**: Detailed score breakdown sheets displaying base points, consistency multipliers, and perfect day bonuses.

### 📱 Offline-First with Cloud Sync
- **Local SQLite / Room Database**: Instant UI responses and full offline capability via Android Room with KSP.
- **Firebase Sync**: Optional authentication via Firebase Auth and background synchronization with Cloud Firestore to persist streaks and settings across device reinstalls.
- **Self-Hosted In-App Updates**: Built-in update detector via Retrofit and Firebase Hosting linking directly to live GitHub Release APKs.
- **Home Screen Widgets**: Jetpack Glance widgets for quick check-ins and glanceable daily habit progress directly from your launcher.

---

## 🛠️ Architecture & Tech Stack

```text
com.example/
├── data/           # Room Database, DAOs, Firestore & Habit Repositories, Scoring Engine
├── receiver/       # Exact Alarm Receivers (Boot, IncompleteHabits, Leaderboard, FCM)
├── ui/
│   ├── screens/    # Dashboard (Today, Insights, Board, Settings), Auth, Onboarding
│   └── theme/      # Custom Material 3 Theming, Color Palettes, Figtree Typography
├── updater/        # Retrofit update checker & background APK downloader
├── util/           # NotificationHelper, HapticsEngine, DateUtils
└── widget/         # Glance App Widgets (QuickCheckIn, HabitProgress)
```

- **Language:** Kotlin (100%)
- **UI Toolkit:** Jetpack Compose with Material 3
- **State Management:** MVVM with Kotlin Coroutines & `StateFlow`
- **Persistence:** Android Room SQLite + Google Cloud Firestore
- **Networking:** Retrofit 2, OkHttp 3, Firebase SDKs
- **Widgets:** AndroidX Glance
- **Target OS:** Android 7.0 (API 24) through Android 17 (API 37)

---

## 🚀 Getting Started

### Prerequisites
- [Android Studio Panda 3 Patch 1 (2025.3.3)](https://developer.android.com/studio) or newer
- JDK 17 (or JDK 11 minimum)
- Android SDK 37.0 installed via SDK Manager
- A Firebase project with Auth and Firestore enabled

### Installation & Setup

1. **Clone the Repository:**
   ```bash
   git clone https://github.com/MrResolution/Habit-traker-.git
   cd Habit-traker-
   ```

2. **Configure Firebase:**
   Place your `google-services.json` file inside the `app/` directory:
   ```bash
   cp /path/to/your/google-services.json app/google-services.json
   ```

3. **Configure Environment Secrets:**
   Copy the example environment file and provide any required local secrets:
   ```bash
   cp .env.example .env
   ```

4. **Build the Project:**
   ```bash
   ./gradlew assembleDebug
   ```

5. **Install on Device or Emulator:**
   ```bash
   ./gradlew installDebug
   ```

---

## 📓 Development & Releases

- Comprehensive milestone logs, technical architectural notes, and changelogs are documented in [devlog.md](devlog.md).
- Version release history and user-facing updates are tracked in [RELEASE_NOTES.md](RELEASE_NOTES.md).
- Privacy and data usage details are provided in [PRIVACY_POLICY.md](PRIVACY_POLICY.md).

---

## 📄 License

This project is open-source under the [MIT License](LICENSE).
