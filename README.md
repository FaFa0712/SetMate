# Setmate

A gym social app built with plain HTML, CSS and JavaScript. Accounts and all data are stored in **Firebase** (Authentication + Firestore), and the app is served by **Firebase Hosting**, which gives it a free https address so it can be installed on Android.

## Files

- `public/`: everything the browser loads (this folder is what gets published)
  - `index.html`: the page structure, background and bottom navigation
  - `styles.css`: all the styling (light and dark mode, palette at the top)
  - `app.js`: all the app logic, with comments for each section
  - `firebase.js`: the data layer: accounts, profile, check-ins, food log, feedback
  - `firebase-config.js`: **your Firebase project settings go here**
  - `sw.js`, `manifest.webmanifest`, `icons/`: installable app (PWA) files
  - `exercises/`: exercise animations (see `public/exercises/README.md`)
- `firestore.rules`: who can read and write what in the database
- `firebase.json`, `.firebaserc`, `firestore.indexes.json`: Firebase project config
- `tools/make-icons.js`: draws the app icons; `tools/list-exercises.js`: lists the animations (runs before every deploy)

## Live app and Firebase project

- **Live address:** https://setmate.web.app
- **Old address:** https://gimmy-f54af.web.app still shows the same app (both are published by every deploy), so old links and installs keep working
- **Firebase console:** https://console.firebase.google.com/project/gimmy-f54af/overview
- **Project ID:** `gimmy-f54af` (the project ID can’t be renamed; users never see it), database in **eur3 (Europe)**, Email/Password login switched on

To publish changes, install the Firebase tools once, log in, and deploy from this folder:

```
npm install -g firebase-tools
firebase login
firebase deploy
```

`firebase deploy` publishes the app (hosting), the security rules (`firestore.rules`) and the login settings (`auth` in `firebase.json`). To publish only the app: `firebase deploy --only hosting`.

## The database

| Where                        | What it holds                                                     |
| ---------------------------- | ----------------------------------------------------------------- |
| Authentication               | each account's email and password (Google stores only a hash)     |
| `users/{id}`                 | username, email, profile (name, measurements, records, targets, settings) |
| `users/{id}/checkins/{day}`  | gym check-ins with their photo, grade and notes                   |
| `users/{id}/replies/{id}`    | your replies on buddies' check-ins                                |
| `users/{id}/food/{id}`       | every food you log: day, meal, amount, calories and macros        |
| `usernames/{name}`           | which account owns a username (keeps them unique)                 |
| `feedback/{id}`              | messages from Settings › Support the app                          |
| `posts/{id}`                 | **shared feed**: workout posts every signed-in user can see, with each person's reactions and the comment count |
| `posts/{id}/comments/{id}`   | comments and "sent workouts" on a post                            |
| `profiles/{id}`              | public card used to find friends: name, username, colour, search words, challenge week |
| `buddyRequests/{from_to}`    | a pending "be my gym buddy" request                               |
| `buddies/{idA_idB}`          | two people who are gym buddies                                    |
| `users/{id}/checkins/{day}/replies/{id}` | buddies' replies on a check-in                        |

See and edit all of it in the Firebase console under **Firestore Database** and **Authentication**. Feedback is under `feedback`.

The rules in `firestore.rules` make sure everyone can only read and change their own data. The one exception is the shared feed: every signed-in user can read posts and comments, but only the author can delete a post, and people can only add or remove their own reactions and comments. Firestore also keeps a copy on the device, so the app works offline and syncs when the connection is back.

**Backups:** data in Firestore is stored by Google and isn't lost if your computer breaks. For extra safety (e.g. against deleting something by mistake), turn on **Firestore › Disaster recovery › Point-in-time recovery** or scheduled backups (these need the Blaze plan).

## Run it on your computer (without touching real data)

To test without touching real data, switch `public/firebase-config.js` to the demo config written in the comment at its bottom (project ID `demo-gimmy`). The app then uses the **Firebase emulators**: a local copy of Authentication, Firestore and Hosting. Nothing is sent to Google. The emulators need **Java 21 or newer**.

```
firebase emulators:start --project demo-gimmy
```

Then open http://localhost:5000. The emulator dashboard (accounts and data) is at http://localhost:4000. Emulator data is wiped when you stop it. Switch the config back before deploying.

## Use it on Android (and any browser)

- **Browser:** open https://setmate.web.app on any computer or phone.
- **Install on Android:** open the address in Chrome, then tap **Install app** in the menu (or Settings › Install Setmate inside the app). It opens full screen with its own icon. The phone's back button closes popups; long-press the icon for shortcuts to the Food log and the workout form.

## Native Android app (Kotlin)

`android/` is a native Android app in Kotlin (Jetpack Compose) with the same look, using the same Firebase project, so accounts and data are shared with the website.

- **Has:** log in / sign up / forgot password / finish setup, shared feed (react, comment, follow, post with exercise suggestions, delete own posts), food log with the four concentric rings and targets, buddies (search, requests, group, weekly challenge, minimum days), profile (name, measurements, light/dark, change password, log out, delete account).
- **Web only for now:** gym calendar with photo check-ins, buddy feed and replies, exercise animations, personal records, supplements, change email, feedback, custom foods.
- **Build:** open `android/` in Android Studio, or run `gradlew assembleDebug` in `android/` (needs JDK 17+ and the Android SDK with platform 37.2). The APK lands in `android/app/build/outputs/apk/debug/`. Unit tests: `gradlew testDebugUnitTest` (checks the calorie, search and colour logic matches the website).
- **Install on a phone:** copy the APK to the phone and open it; Android asks to allow installing from that source once.

## What is inside

- **Accounts:** sign up with email, username and password; log in with your email; "Forgot password?" emails a reset link
- **Feed (shared):** everyone's workout posts, newest first, with real reactions, comments and "Send yours"; follow people by username and see only them under Following; search people, exercises and workouts; delete your own posts (× on the post, or in Profile › My workouts)
- **Exercise guide:** tap any exercise for form tips and its animation (or "Unavailable graphic")
- **Post a workout:** type a letter or two to pick exercises from suggestions, then set sets × reps
- **Food:** log what you eat per meal, see calories and protein / carbs / fat against your daily target
- **My targets (in Food):** daily calories and macros from your body stats, workouts and goal
- **Profile:** time in the gym, measurements, personal records, supplements
- **Settings (gear icon on the profile):** change email (confirmed by a link to the new address) or password, log out, appearance, install, Support the app (share, feedback, try Pro), terms and conditions, Delete my account (removes the account and all its data)
- **Buddies (free for everyone for now):** search friends by name or @username and send a buddy request; you become buddies when they accept (requests show as a red dot on the Buddies tab). Gym calendar with photo check-ins; check-ins marked "share with my gym buddies" appear in your buddies' Buddy feed, where they can reply. The Group tab shows everyone's gym days this week, and anyone below the weekly minimum gets that week's challenge (the same one for everyone in the group, new every Monday)

## Good to know

- **Free plan limits (Spark):** 1 GB of database storage, 50,000 reads and 20,000 writes a day, 10 GB of hosting storage and 360 MB of hosting downloads a day. The exercise videos are 2–7 MB each, so with many users the daily download limit is the first one you'd reach; compressing the videos or moving to the pay-as-you-go Blaze plan solves that.
- Pro features are free for everyone for now. No payments are taken.
- Calorie targets are estimates (Mifflin-St Jeor formula), not medical advice.
- The feed and Buddies are real. Only your name and username are searchable; check-ins are seen only by buddies, and only the ones you share.
