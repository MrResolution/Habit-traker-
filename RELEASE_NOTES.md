# Habit Tracker - Release Notes

Welcome to the **Habit Tracker** release notes. This document details all user-facing changes, features, UX improvements, and bug fixes introduced in recent releases.

---

## 🦊 Unreleased

### 👋 A New Start
* **Do one habit first**: Pick a small habit, do it on the spot, and meet the fox. Your name, avatar and reminder come after that.
* **No account needed**: Use the app without signing in. When you create an account or sign in later, your habits come with you and are added to what the account already has.
* **The leaderboard is your choice**: Nobody sees you there until you join. Leave again under **Settings > Show me on the board**.
* **Fewer questions**: The app only asks to send notifications once you have a reminder.

### 📅 A New Today
* **What's next comes first**: The next habit is on top as its interactive card, in the order of your reminders. Everything else that is open follows, sleep last.
* **Done is done**: A finished habit becomes a quiet row. Tap it to open its card again and take something back.
* **Your week**: A paw print for every full day. Tap an earlier day to tick off what you forgot.
* **The fox shows how far you are**, and celebrates a perfect day with you. Holding the panel still works.

### 📊 New Insights
* **Week and month**: The fox sums up how it went. Tap a day to see what was missed, or look at a whole month as a calendar with a paw print for every perfect day.
* **Advice you can act on**: Insights names the habit that slips most and offers a smaller goal in one tap.
* **Every habit has a page**: Its streaks, the last two weeks, and how far it is to your best.
* **What it adds up to**: Glasses, pages, kilometres and hours of the week.
* **Milestones are a path** that the fox walks along with your streak.

### 🏆 New Board
* **How to move up**: Your place, how far it is to the next person, and what finishing today's habits would bring.
* **Points or streak**: Rank everybody by either.
* **Where your points come from**: Every part of your score, with the consistency bonus. Only you can open yours.
* **Look before you join**: See the place you would have and exactly what others would see.

### ⚙️ New Settings, and a new way to add habits
* **Type it and see it**: "Run 3 km" becomes its card while you type. No category to choose, and reminders take one tap.
* **Change everything about a habit**: Its name, goal, reminders and category are on one page. No more hidden swipes.
* **Your phone's time picker** replaces typing hours and minutes.

### ✨ Fox Celebrations
* **A fox for every habit**: Completing a habit opens a full-screen fox that acts it out, then shrinks back into the card. There are eight: water, gym, meditation, reading, running, sleep, study, and a victory dance for everything else.
* **Your numbers**: The fox shows the points you earned and rolls your streak up to its new value. Finishing the last habit of the day is a **Perfect day!**
* **Its own music**: Each fox has a short, soft acoustic piece that follows what it does.
* **In your control**: Tap anywhere to skip. Turn it off under **Settings > Fox celebrations**. It also stays away when animations are turned off in Android, and is silent when task sounds are off.

### 🧩 Interactive Habit Cards
* **Do it bit by bit**: Water, gym, reading and running cards count your glasses, sets, pages and kilometres. Every tap adds one, and a button takes it back.
* **Timers on the card**: Meditation breathes with you, and studying fills one sheet per block. A timer keeps running when the app is closed and tells you when it is done.
* **Timers on the lock screen**: A running timer counts down there, with buttons to pause and finish. On Android 16 and newer it is also in the status bar while you use other apps.
* **Sleep**: Say good night, and rate the night in the morning.
* **Goals from the name**: "Read 20 pages" or "30 min workout" is all it needs. Change the goal, or go back to a simple tick, by holding the card or by tapping the habit in **Settings**.
* **Your week in paw prints** on all other cards.

### 🐛 Bug Fixes
* **Reminders are on time**: On Android 14 and newer, they could come up to an hour late in a new installation.
* **Widgets keep up**: A habit ticked on a widget, or in the app, shows on the widget right away.
* **The clock and battery** can be read on the welcome and sign-in screens in both themes.
* **A sharper fox**: The fox pictures had ragged edges. They are drawn anew, and the fox sits in the middle during the welcome.
* **"Enable notifications"** goes away as soon as they are allowed.
* **Custom avatars in the released app**: Their pictures were missing from release builds.
* **Streaks update right away**: Checking or unchecking a habit now updates the streak on its card immediately, not the next time the app is opened.
* **The leaderboard switch tells the truth**: Earlier versions put everybody on the leaderboard. Whoever is on it now sees the switch turned on, and can turn it off to leave.
* **Leaderboard colors** follow the theme chosen in the app, not only the one of the phone.
* **"Drink 8 glasses"** is recognized as water.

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
