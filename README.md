# Setmate

A gym social app for **Android** and the **web**, written in **Kotlin Multiplatform** with **Compose Multiplatform**: one Kotlin codebase draws every screen and holds all the logic for both platforms. Share workouts with everyone, keep private ones for yourself, follow your progress per exercise, log what you eat, and train with buddies through photo check-ins and weekly challenges.

Accounts and data live in **Firebase** (Authentication + Firestore); the web app is served by **Firebase Hosting**.

- **Live web app:** https://setmate.web.app
- **Targets:** Android 8.0+ (`androidTarget`) and the browser (Kotlin/Wasm, `wasmJs`); the web service worker is Kotlin too (Kotlin/JS)
- **License:** MIT (see [License and credits](#license-and-credits))

## Contents

1. [Try it in two minutes](#try-it-in-two-minutes)
2. [Build and run it yourself](#build-and-run-it-yourself)
3. [Try the key features](#try-the-key-features)
4. [How the code is shared](#how-the-code-is-shared)
5. [What is inside](#what-is-inside)
6. [The database and its security rules](#the-database-and-its-security-rules)
7. [Run everything locally with the Firebase emulators](#run-everything-locally-with-the-firebase-emulators)
8. [Publishing (project owner)](#publishing-project-owner)
9. [Good to know](#good-to-know)
10. [License and credits](#license-and-credits)

## Try it in two minutes

1. Open **https://setmate.web.app** in a current browser (Chrome or Edge 119+, Firefox 120+, Safari 18.2+). It works on a phone too, and can be installed to the home screen.
2. Tap **Create an account** and enter any email, a username and a password of at least 8 characters. No confirmation email is needed to start.
3. The **Feed** already has workouts from eight fictional demo people, so there's something to react to, comment on and search.

For the Android app, build it as described below (one Gradle command), then follow [Try the key features](#try-the-key-features) with one account on the web and another on Android to see both platforms talk to each other live.

## Build and run it yourself

### What you need

| Tool | Version | Notes |
| ---- | ------- | ----- |
| JDK | 21 | e.g. Temurin 21. Set `JAVA_HOME`, or use the JDK bundled with Android Studio |
| Android SDK | platform **37.2** | Android Studio installs it, or run `sdkmanager "platforms;android-37.2"`. Accept the licences once with `sdkmanager --licenses` |
| Android device or emulator | Android 8.0 (API 26) or newer | only for the Android app |
| A current browser | see above | only for the web app |

Tell Gradle where the SDK is with the `ANDROID_HOME` environment variable, or a `local.properties` file in the project folder containing `sdk.dir=/path/to/Android/sdk` (Android Studio writes this file for you when you open the project).

Everything else (Gradle 9.9.3, Kotlin 2.5.0, Compose Multiplatform 1.13.0, the Firebase SDKs, and Node.js for the web build) is downloaded by the Gradle wrapper on the first build, which takes a few minutes. On Windows, use `gradlew.bat` instead of `./gradlew` in the commands below.

```
git clone https://github.com/FaFa0712/SetMate.git
cd SetMate
```

### Android

Connect a phone with USB debugging on, or start an emulator, then:

```
./gradlew :androidApp:installDebug
```

This builds the debug APK, installs it, and you'll find **Setmate** in the app drawer. To build an APK file instead:

| What | Command | Result |
| ---- | ------- | ------ |
| Debug APK | `./gradlew :androidApp:assembleDebug` | `androidApp/build/outputs/apk/debug/androidApp-debug.apk` |
| Release APK (R8-shrunk) | `./gradlew :androidApp:assembleRelease` | `androidApp/build/outputs/apk/release/androidApp-release.apk` |
| Staging APK (release build that can point at the emulators) | `./gradlew :androidApp:assembleStaging` | `androidApp/build/outputs/apk/staging/androidApp-staging.apk` |

Install an APK with `adb install -r <file>.apk`, or copy it to the phone and open it (Android asks once to allow installing from that source). Release and staging builds are signed with the standard Android debug key, which Gradle creates automatically, so anyone can build them.

You can also open the project folder in Android Studio and run the **androidApp** configuration.

### Web

```
./gradlew :shared:wasmJsBrowserProductionRun
```

This compiles the app to WebAssembly and serves it at **http://localhost:8080** (stop it with Ctrl+C). Use `wasmJsBrowserDevelopmentRun` for a faster, unoptimised build. Both use the same live database as https://setmate.web.app, so accounts made on either work everywhere.

To build the files for hosting:

```
./gradlew :shared:wasmJsBrowserDistribution
```

The result is in `shared/build/dist/wasmJs/productionExecutable/`.

### Unit tests

```
./gradlew :shared:testAndroidHostTest
```

These are the shared tests in `shared/src/commonTest/` (32 tests: calorie targets, search with and without accents, colours, challenges, records, progress per exercise, food search, and reading older stored documents). Results are in `shared/build/test-results/`.

## Try the key features

Use two accounts to see everything, ideally **A on the web and B on Android**:

1. **Sign up** on both: **Create an account**, then email, username and password.
2. **Feed:** react with 💪 🔥 👏, open the comments, tap **Send yours** to answer a post with your own workout, **Follow** someone and switch to **Following**. Search the feed for workouts, exercises or people.
3. **Exercise guide:** tap an exercise on any post (for example *Goblet squat*) to see form tips and its animation.
4. **Post a workout:** tap the **+** button and keep **Public**. Type `sq` and pick a squat, set sets, reps and weight, add more exercises, then **Post workout**. It's posted to the shared feed for everyone.
5. **Private workout:** tap **+** again and choose **Private**. Add notes and the day you trained, then **Save private workout**. Only you can see it. Each exercise starts from what you did last time.
6. **Progress:** on **Profile**, open **Progress** for a chart per exercise with the change since last time, and **My workouts** for public and private workouts together.
7. **Food:** on **Food**, add what you ate to a meal. Search works without accents, so `mamaliga` finds *mămăligă*. Remove an entry and tap **Undo**. Open **My targets** to get daily calories and macros from your body stats, training and goal.
8. **Buddies (both platforms, live):** on A, go to **Buddies › Group**, search B's username under **Find your friends** and tap **Add**. B's **Buddies** tab gets a badge and a **Buddy request**; tap **Accept**. Both screens update on their own, with no refresh.
9. **Check-ins:** on **Buddies › Calendar**, tap today and **Check in** with a gym photo, a grade and **Share with my gym buddies** ticked. It appears in the other person's **Buddy feed**, where they can reply and grade it. **Group** shows everyone's gym days this week; anyone below the weekly minimum gets that week's challenge.
10. **Settings** (gear icon on **Profile**): light, dark or auto theme, change email or password, Support the app, terms, log out, and **Delete my account**, which removes the account and all its data.

## How the code is shared

```
shared/          the app itself, used by both platforms
  commonMain/      every screen (ui/), app state (AppModel.kt), rules for targets, search,
                   challenges and records (Logic.kt), the Firebase data layer (data/)
  androidMain/     Firebase Android SDK, photo picker and camera, video player, back button
  wasmJsMain/      Firebase JS SDK, file picker, video, browser history, the loading page
  commonTest/      unit tests for the shared logic
androidApp/      the Android app around shared/ (manifest, launcher icon, R8 settings)
webWorker/       the web app's service worker in Kotlin/JS, compiled to sw.js
web/exercises/   exercise animations (see web/exercises/README.md)
```

**About 83% of the app's Kotlin is shared:** 7,124 lines in `commonMain`, against 1,503 platform-specific lines (`androidMain` 620, `wasmJsMain` 690, `androidApp` 44, `webWorker` 149), with tests not counted. Every screen, the navigation, the state, the business rules and the whole data layer are common code.

The platform-specific parts sit behind small seams:

- `Platform`, `Auth` and `Store` interfaces in `commonMain/platform/` describe what the app needs from the device and from Firebase: sign-in, documents, queries, live listeners and batched writes; settings, connectivity, sharing, image decoding, the install prompt, app shortcuts and time zones. `androidMain` implements them with the Firebase Android SDK, and `wasmJsMain` with the Firebase JS SDK through Kotlin/Wasm JS interop. Each app sets the one `platform` object at startup, and the data layer (`data/Repo.kt`) is written once against these interfaces.
- `expect`/`actual` composables cover the three UI pieces that must be native: the photo picker, the exercise video player and the system back button.

## What is inside

- **Accounts:** sign up with email, username and password; log in with your email; **Forgot password?** emails a reset link
- **Feed (shared):** everyone's workout posts, newest first, with reactions, comments and **Send yours**; follow people and see only them under **Following**; search people, exercises and workouts; delete your own posts
- **Exercise guide:** tap any exercise for form tips and its animation (or "No animation yet")
- **Add a workout (the + button):** **Public** (posted to the feed) or **Private** (only you can see it, saved in your profile, with notes and the day you trained). Type a letter or two to pick exercises, then set sets, reps and weight; each exercise starts from what you did last time
- **Food:** log what you eat per meal from 142 foods in 12 groups (meat and fish, dairy, Romanian food, takeaway, drinks, supplements and more), with Undo, and calories and protein, carbs and fat rings against your daily target
- **My targets (in Food):** daily calories and macros from your body stats, workouts and goal
- **Profile:** time in the gym, measurements, personal records, **Progress** (every exercise you've logged, public and private, with a chart from workout to workout and the change since last time), **My workouts**, supplements, who you follow
- **Settings (gear icon on the profile):** change email (confirmed by a link to the new address) or password, log out, light, dark or auto theme, Support the app, terms, **Delete my account** (removes the account and all its data)
- **Buddies:** find friends by name or @username (accents optional: "stefan" finds "Ștefan") and send a request; you become buddies when they accept, live on both devices. Gym calendar with photo check-ins; shared check-ins appear in your buddies' **Buddy feed**, where they can reply and grade. The **Group** tab shows everyone's gym days this week, and anyone below the weekly minimum gets that week's challenge
- **Works offline:** Firestore keeps a copy on the device, so both apps keep working without a connection and sync when it's back; the web app opens offline after one visit (service worker)

## The database and its security rules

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

The rules in `firestore.rules` make sure everyone can only read and change their own data. The exceptions are deliberate: signed-in users can read the shared feed and the public cards, and buddies can read each other's shared check-ins and reply to them.

The Firebase project is `gimmy-f54af` (an internal ID users never see), with its database in **eur3 (Europe)**. The client config in `androidApp/google-services.json` and in the web code is public by design; access is controlled by the security rules.

## Run everything locally with the Firebase emulators

The **Firebase emulators** run Authentication, Firestore and Hosting on your computer, so you can try the app without touching the live data. They need Java 21 and the Firebase CLI (`npm install -g firebase-tools`; no login is needed for this).

```
./gradlew :shared:wasmJsBrowserDistribution
firebase emulators:start --only auth,firestore,hosting --project demo-gimmy
```

- **Web:** open **http://localhost:5000/?emulator**. The `?emulator` switch only works on `localhost` and is remembered for the browser tab.
- **Android emulator:** install a debug or staging build, then run `adb shell run-as app.setmate touch files/use-emulator` and restart the app. It then talks to the emulators on your computer (`10.0.2.2`). Release builds ignore this.

The emulator dashboard (accounts and data) is at http://localhost:4000. The emulators start empty and wipe their data when you stop them.

## Publishing (project owner)

With the Firebase CLI logged in to the project:

```
./gradlew :shared:wasmJsBrowserDistribution
firebase deploy --only hosting
```

This publishes the web app to https://setmate.web.app and to the older address https://gimmy-f54af.web.app, so old links and installs keep working. `firebase deploy --only firestore:rules` publishes the security rules; publish rules before an app version that needs them.

The web build caches well: `index.html`, `setmate.js` and `sw.js` are checked on every visit, so a deploy shows up on the next visit, and the `.wasm` files have content hashes in their names and are cached for a year.

## Good to know

- **Demo people:** the live app has eight fictional demo people (`@example.com` emails that can't receive mail): Ioana Dumitrescu, Radu Marinescu, Bianca Stoica, Tudor Enache, Elena Costache, Mihnea Popa, Sara Lindqvist and Andrei Ghiță. Their workouts, comments, reactions and check-ins were written once with a separate seeding script, through the same security rules as any user. That script isn't part of the app or of this repository. Make your own account to try the app.
- **Free plan limits (Spark):** 1 GB of database storage, 50,000 reads and 20,000 writes a day, 10 GB of hosting storage and 360 MB of hosting downloads a day. The web app is about 4 MB on a first visit (cached after that) and the exercise videos are 2–7 MB each.
- The web app needs a current browser (Chrome or Edge 119+, Firefox 120+, Safari 18.2+); older ones get a clear message instead of a blank page.
- Pro features are free for everyone for now. No payments are taken.
- Calorie targets are estimates (Mifflin-St Jeor formula), not medical advice.
- Only your name and username are searchable; check-ins are seen only by buddies, and only the ones you share; private workouts are seen only by you.

## License and credits

Setmate's code is released under the **MIT License**: see [`LICENSE`](LICENSE).

These third-party assets keep their own licences and are **not** covered by the MIT License:

- **Archivo** and **Archivo Expanded** fonts in `shared/src/commonMain/composeResources/font/`: © 2020 The Archivo Project Authors, under the SIL Open Font License 1.1 (full text in `shared/src/commonMain/composeResources/files/archivo-ofl.txt`).
- **Exercise animations** in `web/exercises/`: by VitalAnimations, used under licence (see [`web/exercises/README.md`](web/exercises/README.md)).

The app also uses Firebase, Compose Multiplatform, kotlinx.coroutines, kotlinx-browser and AndroidX as libraries, each under its own licence.
