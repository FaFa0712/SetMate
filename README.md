# Setmate

A gym social app for Android and the web, written in **Kotlin** with Compose Multiplatform: one codebase draws every screen on both. Accounts and data live in **Firebase** (Authentication + Firestore); the web app is served by **Firebase Hosting**.

## Files

- `shared/`: the app itself, shared by Android and the web
  - `src/commonMain/`: every screen (`ui/`), the app state (`AppModel.kt`), the rules for targets, search, challenges and records (`Logic.kt`) and the Firebase data layer (`data/`)
  - `src/androidMain/`: Android parts: Firebase Android SDK, photo picker and camera, video player, back button
  - `src/wasmJsMain/`: web parts: Firebase JS SDK, file picker, video, browser history; `resources/` holds `index.html` (the loading page), the manifest and icons
  - `src/commonTest/`: unit tests (calorie targets, search, colours, challenges, records, reading stored documents)
- `androidApp/`: the Android app around `shared/` (manifest, launcher icon, signing and R8 settings)
- `webWorker/`: the web app's service worker (opens without a connection), also Kotlin, compiled to `sw.js`
- `web/exercises/`: exercise animations (see `web/exercises/README.md`)
- `firestore.rules`: who can read and write what in the database
- `firebase.json`, `.firebaserc`, `firestore.indexes.json`: Firebase project config

## Live app and Firebase project

- **Live address:** https://setmate.web.app
- **Old address:** https://gimmy-f54af.web.app shows the same app (both are published by every deploy), so old links and installs keep working
- **Firebase console:** https://console.firebase.google.com/project/gimmy-f54af/overview
- **Project ID:** `gimmy-f54af` (users never see it), database in **eur3 (Europe)**, Email/Password login switched on

## Build

Needs **JDK 21** and the **Android SDK** (platform 37.2). Everything goes through the Gradle wrapper:

| What | Command | Result |
| ---- | ------- | ------ |
| Android app, release | `./gradlew :androidApp:assembleRelease` | `androidApp/build/outputs/apk/release/androidApp-release.apk` |
| Android app, debug | `./gradlew :androidApp:assembleDebug` | `androidApp/build/outputs/apk/debug/androidApp-debug.apk` |
| Web app | `./gradlew :shared:wasmJsBrowserDistribution` | `shared/build/dist/wasmJs/productionExecutable/` |
| Unit tests | `./gradlew :shared:testAndroidHostTest` | `shared/build/test-results/` |

**Release signing:** the release APK is signed with this computer's Android debug key (`~/.android/debug.keystore`), the same key as the first Setmate APK, so it installs as an update over it. Build releases on this computer, or copy that file, or phones will refuse the update. For the Play Store, create a real upload key and point `signingConfig` in `androidApp/build.gradle.kts` at it.

**Install on a phone:** copy the APK to the phone and open it; Android asks once to allow installing from that source.

## Publish

Install the Firebase tools once (`npm install -g firebase-tools`, then `firebase login`). Then, from this folder:

```
./gradlew :shared:wasmJsBrowserDistribution
firebase deploy --only hosting
```

`firebase deploy --only firestore:rules` publishes the security rules. Publish rules before an app version that needs them.

The web build caches well: `index.html`, `setmate.js` and `sw.js` are checked on every visit, so a deploy shows up on the next visit; the `.wasm` files have content hashes in their names and are cached for a year. Visitors who open the app once can open it again without a connection.

## Run it on your computer (without touching real data)

The **Firebase emulators** are a local copy of Authentication and Firestore; nothing is sent to Google. They need Java 21.

```
firebase emulators:start --only auth,firestore --project demo-gimmy
```

- **Web:** serve `shared/build/dist/wasmJs/productionExecutable/` with any static server and open `http://localhost:PORT/?emulator`.
- **Android emulator:** install a debug build, then `adb shell run-as app.setmate touch files/use-emulator` and restart the app. It then talks to the emulators on your computer (`10.0.2.2`). Release builds ignore this.

The emulator dashboard (accounts and data) is at http://localhost:4000. Emulator data is wiped when you stop it.

## The database

| Where                        | What it holds                                                     |
| ---------------------------- | ----------------------------------------------------------------- |
| Authentication               | each account's email and password (Google stores only a hash)     |
| `users/{id}`                 | username, email, profile (name, measurements, records, supplements, follows, targets, settings) |
| `users/{id}/checkins/{day}`  | gym check-ins with their photo, grade and notes                   |
| `users/{id}/checkins/{day}/replies/{id}` | buddies' replies on a check-in                        |
| `users/{id}/food/{id}`       | every food you log: day, meal, amount, calories and macros        |
| `usernames/{name}`           | which account owns a username (keeps them unique)                 |
| `feedback/{id}`              | messages from Settings › Support the app                          |
| `posts/{id}`                 | **shared feed**: workout posts every signed-in user can see, with each person's reactions and the comment count |
| `posts/{id}/comments/{id}`   | comments and "sent workouts" on a post                            |
| `profiles/{id}`              | public card used to find friends: name, username, colour, search words, challenge week (no email or private data) |
| `buddyRequests/{from_to}`    | a pending "be my gym buddy" request                               |
| `buddies/{idA_idB}`          | two people who are gym buddies                                    |

The rules in `firestore.rules` make sure everyone can only read and change their own data. The exceptions are deliberate: signed-in users can read the shared feed and the public cards, and buddies can read each other's shared check-ins and reply to them. Firestore keeps a copy on the device, so both apps work offline and sync when the connection is back.

**Backups:** Firestore data is stored by Google and isn't lost if your computer breaks. For extra safety (e.g. against deleting something by mistake), turn on **Firestore › Disaster recovery › Point-in-time recovery** or scheduled backups (these need the Blaze plan).

## What is inside

- **Accounts:** sign up with email, username and password; log in with your email; "Forgot password?" emails a reset link
- **Feed (shared):** everyone's workout posts, newest first, with reactions, comments and "Send yours"; follow people and see only them under Following; search people, exercises and workouts; delete your own posts
- **Exercise guide:** tap any exercise for form tips and its animation (or "No animation yet")
- **Post a workout:** type a letter or two to pick exercises from suggestions, then set sets × reps
- **Food:** log what you eat per meal (Undo if you remove something by mistake), with calories and protein / carbs / fat rings against your daily target
- **My targets (in Food):** daily calories and macros from your body stats, workouts and goal
- **Profile:** time in the gym, measurements, personal records, supplements, who you follow, your workouts
- **Settings (gear icon on the profile):** change email (confirmed by a link to the new address) or password, log out, light / dark / auto, Support the app, terms, Delete my account (removes the account and all its data)
- **Buddies:** find friends by name or @username (accents optional: "stefan" finds "Ștefan") and send a request; you become buddies when they accept, live on both phones. Gym calendar with photo check-ins; shared check-ins appear in your buddies' Buddy feed, where they can reply and grade. The Group tab shows everyone's gym days this week, and anyone below the weekly minimum gets that week's challenge

## Good to know

- **Free plan limits (Spark):** 1 GB of database storage, 50,000 reads and 20,000 writes a day, 10 GB of hosting storage and 360 MB of hosting downloads a day. The web app is about 4 MB on a first visit (cached after that) and the exercise videos are 2–7 MB each, so with many users the daily download limit is the first one you'd reach; the Blaze plan removes it.
- The web app needs a current browser (Chrome or Edge 119+, Firefox 120+, Safari 18.2+); older ones get a clear message instead of a blank page.
- Pro features are free for everyone for now. No payments are taken.
- Calorie targets are estimates (Mifflin-St Jeor formula), not medical advice.
- Only your name and username are searchable; check-ins are seen only by buddies, and only the ones you share.
