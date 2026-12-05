# Setmate

A gym social app for Android and the web, written in **Kotlin** with Compose Multiplatform: one codebase draws every screen on both. Accounts and data live in **Firebase** (Authentication + Firestore); the web app is served by **Firebase Hosting**.

## Files

- `shared/`: the app itself, shared by Android and the web
  - `src/commonMain/`: every screen (`ui/`), the app state (`AppModel.kt`), the rules for targets, search, challenges and records (`Logic.kt`) and the Firebase data layer (`data/`)
  - `src/androidMain/`: Android parts: Firebase Android SDK, photo picker and camera, video player, back button
  - `src/wasmJsMain/`: web parts: Firebase JS SDK, file picker, video, browser history; `resources/` holds `index.html` (the loading page), the manifest and icons
  - `src/commonTest/`: unit tests (calorie targets, search, colours, challenges, records, progress per exercise, food search, reading stored documents)
- `androidApp/`: the Android app around `shared/` (manifest, launcher icon, signing and R8 settings)
- `webWorker/`: the web app's service worker (opens without a connection), also Kotlin, compiled to `sw.js`
- `web/exercises/`: exercise animations (see `web/exercises/README.md`)
- `tools/demo/` (on this computer only, not in git): the demo people and their workouts, comments and photos, plus the security-rules tests (see **Demo accounts** below)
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
| Android app, staging (release build you can point at the emulators) | `./gradlew :androidApp:assembleStaging` | `androidApp/build/outputs/apk/staging/androidApp-staging.apk` |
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
- **Android emulator:** install a debug or staging build, then `adb shell run-as app.setmate touch files/use-emulator` and restart the app. It then talks to the emulators on your computer (`10.0.2.2`). Release builds ignore this.

The emulator dashboard (accounts and data) is at http://localhost:4000. Emulator data is wiped when you stop it.

## The database

| Where                        | What it holds                                                     |
| ---------------------------- | ----------------------------------------------------------------- |
| Authentication               | each account's email and password (Google stores only a hash)     |
| `users/{id}`                 | username, email, profile (name, measurements, records, supplements, follows, targets, settings) |
| `users/{id}/checkins/{day}`  | gym check-ins with their photo, grade and notes                   |
| `users/{id}/checkins/{day}/replies/{id}` | buddies' replies on a check-in                        |
| `users/{id}/food/{id}`       | every food you log: day, meal, amount, calories and macros        |
| `users/{id}/workouts/{id}`   | **private workouts**: name, exercises ("Bench press 4×8 · 80 kg"), notes and the day; only the owner can read them, not even buddies |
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
- **Add a workout (the + button):** choose **Public** (posted to the feed) or **Private** (only you can see it, saved in your profile, with notes and the day you trained). Type a letter or two to pick exercises, then set sets, reps and weight; each exercise starts from what you did last time
- **Food:** log what you eat per meal from 142 foods in 12 groups (meat and fish, dairy, Romanian food, takeaway, drinks, supplements and more; search works without accents: "mamaliga" finds mămăligă), with Undo, and calories and protein / carbs / fat rings against your daily target
- **My targets (in Food):** daily calories and macros from your body stats, workouts and goal
- **Profile:** time in the gym, measurements, personal records, **Progress** (every exercise you've logged, public and private, with a chart from workout to workout and the change since last time), **My workouts** (public and private together, open one to see what changed), supplements, who you follow
- **Settings (gear icon on the profile):** change email (confirmed by a link to the new address) or password, log out, light / dark / auto, Support the app, terms, Delete my account (removes the account and all its data)
- **Buddies:** find friends by name or @username (accents optional: "stefan" finds "Ștefan") and send a request; you become buddies when they accept, live on both phones. Gym calendar with photo check-ins; shared check-ins appear in your buddies' Buddy feed, where they can reply and grade. The Group tab shows everyone's gym days this week, and anyone below the weekly minimum gets that week's challenge

## Demo accounts

The live app has eight demo people, so it doesn't look empty to the people testing it. They're fictional (`@example.com` emails that can't receive mail): Ioana Dumitrescu, Radu Marinescu, Bianca Stoica, Tudor Enache, Elena Costache, Mihnea Popa, Sara Lindqvist and Andrei Ghiță. Each has five weeks of workouts (some posted, the rest private, with weights going up week by week), comments and reactions on each other's posts, buddies and buddy requests, photo check-ins with replies, three days of food and a filled-in profile.

- **Logins:** `tools/demo/logins/accounts-production.txt` lists every email and username; they share the password in `password-production.txt` next to it. The `logins/` folder stays on this computer (it's in `.gitignore`).
- **Testers can log in as any of them**, or make their own account and send one of them a buddy request.
- **Refresh it:** the content is dated relative to the day it was written ("5h ago", "4 of 4 gym days this week"), so it ages. To write it again for today:

```
cd tools/demo
npm install
node seed.mjs production --yes --wipe
```

`--wipe` first deletes only what the demo people wrote, then writes it all again. Every write goes through the normal security rules as that person, so the script can't touch anyone else's data. It stops before creating anything if one of its usernames already belongs to a real user. Use `node seed.mjs emulator` to try it on the emulators first (`node seed-verify.mjs` then checks the counts and that private data stays private).

**Check the live app:** `node live-check.mjs` signs in as Tudor on the live app and confirms he can see the feed but not another person's private workouts, food or check-ins.

**Why it isn't in git:** these scripts are JavaScript (Node.js, using the Firebase JS SDK and a browser to draw the photos). They aren't part of the app, and committing them would make the repository about 86% Kotlin instead of over 99%. Copy the folder along if you move the project to another computer.

**Security-rules tests:** with the emulators running, `node rules-test.mjs` in `tools/demo` checks 41 cases: buddy requests, check-ins and private workouts. It clears the emulator data first.

## Good to know

- **Free plan limits (Spark):** 1 GB of database storage, 50,000 reads and 20,000 writes a day, 10 GB of hosting storage and 360 MB of hosting downloads a day. The web app is about 4 MB on a first visit (cached after that) and the exercise videos are 2–7 MB each, so with many users the daily download limit is the first one you'd reach; the Blaze plan removes it.
- The web app needs a current browser (Chrome or Edge 119+, Firefox 120+, Safari 18.2+); older ones get a clear message instead of a blank page.
- Pro features are free for everyone for now. No payments are taken.
- Calorie targets are estimates (Mifflin-St Jeor formula), not medical advice.
- Only your name and username are searchable; check-ins are seen only by buddies, and only the ones you share; private workouts are seen only by you.
