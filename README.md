# Setmate

A gym social app for **Android** and the **web**, written in **Kotlin Multiplatform** with **Compose Multiplatform**: one Kotlin codebase draws every screen and holds all the logic for both platforms. Share workouts with everyone, keep private ones for yourself, follow your progress per exercise, log what you eat, and train with buddies through photo check-ins and weekly challenges.

Accounts and data live in **Firebase** (Authentication + Firestore); the web app is served by **Firebase Hosting**.

- **Live web app:** https://setmate.web.app
- **Targets:** Android 8.0+ (`androidTarget`) and the browser (Kotlin/Wasm, `wasmJs`); the web service worker is Kotlin too (Kotlin/JS)
- **Shared code:** about 83% of the app's Kotlin is common to both platforms
- **License:** MIT (see [License and credits](#license-and-credits))

## Contents

1. [Quick start for judges](#quick-start-for-judges)
2. [Try the live web app (nothing to install)](#try-the-live-web-app-nothing-to-install)
3. [Set up your computer (once)](#set-up-your-computer-once)
4. [Run the Android app](#run-the-android-app)
5. [Run the web app](#run-the-web-app)
6. [Run the tests](#run-the-tests)
7. [Try the key features](#try-the-key-features)
8. [How the code is shared](#how-the-code-is-shared)
9. [What is inside](#what-is-inside)
10. [The database and its security rules](#the-database-and-its-security-rules)
11. [Run everything locally with the Firebase emulators](#run-everything-locally-with-the-firebase-emulators)
12. [Troubleshooting](#troubleshooting)
13. [Publishing (project owner)](#publishing-project-owner)
14. [Good to know](#good-to-know)
15. [License and credits](#license-and-credits)

## Quick start for judges

There are three ways to look at Setmate. Pick any of them; the [feature walkthrough](#try-the-key-features) works with all three.

| Way | What you need | Time | Steps |
| --- | ------------- | ---- | ----- |
| **Use the live web app** | A current browser | 2 minutes | [Try the live web app](#try-the-live-web-app-nothing-to-install) |
| **Build and run the web app** | JDK 21 and Git | about 10 minutes the first time | [Set up](#set-up-your-computer-once), then [Run the web app](#run-the-web-app) |
| **Build and run the Android app** | JDK 21, Git, the Android SDK and an emulator or phone | about 15–30 minutes the first time, mostly downloads | [Set up](#set-up-your-computer-once), then [Run the Android app](#run-the-android-app) |

The short version, once the [setup](#set-up-your-computer-once) is done:

```
git clone https://github.com/FaFa0712/SetMate.git
cd SetMate
./gradlew :androidApp:installDebug              # Android: builds and installs on the connected device or emulator
./gradlew :shared:wasmJsBrowserProductionRun    # Web: builds and serves the app at http://localhost:8080
./gradlew :shared:testAndroidHostTest           # the 32 shared unit tests (needs the Android SDK)
```

On Windows, write `.\gradlew.bat` (PowerShell) or `gradlew.bat` (Command Prompt) instead of `./gradlew`.

Every build talks to the same live database as https://setmate.web.app, so an account made in one place works everywhere, and an Android user and a web user see each other live. To try everything without touching the live data, see [Run everything locally with the Firebase emulators](#run-everything-locally-with-the-firebase-emulators).

## Try the live web app (nothing to install)

1. Open **https://setmate.web.app** in a current browser: Chrome or Edge 119+, Firefox 120+, or Safari 18.2+. It works on a phone too, and can be installed to the home screen.
2. Tap **Create an account** and enter an email, a username (for example `judge_a`) and a password of at least 8 characters. The email isn't checked by a confirmation link, so a made-up address such as `judge.a@example.com` works. Only **Forgot password?** needs a real one.
3. You land on the **Feed**, which already has workouts from eight fictional demo people, so there's something to react to, comment on and search.

Then follow [Try the key features](#try-the-key-features).

## Set up your computer (once)

Setmate builds with the **Gradle wrapper** in the repository: it downloads the right Gradle (9.9.3), Kotlin (2.5.0), Compose Multiplatform (1.13.0), the Firebase SDKs and, for the web build, Node.js and webpack by itself. You only install the tools below.

### What you need

| Tool | Needed for | Version | Check with |
| ---- | ---------- | ------- | ---------- |
| Git | everything | any | `git --version` |
| JDK | everything | **21** | `java -version` (it must say 21) |
| Android SDK | the Android app and the unit tests | platform **37.2**, build-tools **36.0.0** | see below |
| Android emulator or phone | the Android app only | Android 8.0 (API 26) or newer | `adb devices` |
| Browser | the web app only | Chrome/Edge 119+, Firefox 120+, Safari 18.2+ | |

The web app builds without the Android SDK; the Android app and the unit tests need it. A computer with 8 GB of RAM or more is recommended (Gradle is allowed up to 4 GB), with about 10 GB of free disk space for the SDK, an emulator image and the downloads.

### 1. JDK 21

Install a JDK 21, for example Eclipse Temurin:

| System | Command |
| ------ | ------- |
| Windows | `winget install EclipseAdoptium.Temurin.21.JDK` |
| macOS | `brew install --cask temurin@21` |
| Ubuntu / Debian | `sudo apt install openjdk-21-jdk` |

Or download it from https://adoptium.net. Open a new terminal and check that `java -version` says 21. If another Java version comes first, set `JAVA_HOME` to the JDK 21 folder. Android Studio also bundles a suitable JDK.

### 2. Android SDK (Android app and tests)

**Option A: Android Studio (easiest).** Install Android Studio from https://developer.android.com/studio and open it once, so it installs the SDK. Then, in **Settings › Languages & Frameworks › Android SDK**, install the **Android SDK Platform for API 37.2** under **SDK Platforms**, and **Android SDK Build-Tools 36.0.0** and **Android SDK Platform-Tools** under **SDK Tools** (tick **Show Package Details** to see versions). Android Studio also offers to install missing parts when you open the project.

**Option B: command line only.** Download the **Command line tools only** package from https://developer.android.com/studio, unzip it so that the tools end up in `<sdk>/cmdline-tools/latest/bin/`, then run from that `bin` folder:

```
sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-37.2" "build-tools;36.0.0"
```

Answer `y` to accept the licences (Gradle can't build without them).

**Tell Gradle where the SDK is.** Either set the `ANDROID_HOME` environment variable to the SDK folder, or create a file called `local.properties` in the project folder (after cloning, below) with one line:

```
sdk.dir=/path/to/Android/sdk
```

Android Studio's default SDK folders are `C:/Users/<you>/AppData/Local/Android/Sdk` on Windows, `/Users/<you>/Library/Android/sdk` on macOS, and `/home/<you>/Android/Sdk` on Linux. On Windows, write the path with forward slashes, as shown. Android Studio writes `local.properties` for you when you open the project.

### 3. An Android device (Android app only)

**An emulator:** in Android Studio, open **Device Manager**, create a device with a recent system image (for example a Pixel with Android 15) and start it. Or, from the command line:

```
sdkmanager "emulator" "system-images;android-35;google_apis;x86_64"
avdmanager create avd -n setmate -k "system-images;android-35;google_apis;x86_64" -d pixel_6
emulator -avd setmate
```

`emulator` is in `<sdk>/emulator/` and `avdmanager` next to `sdkmanager`. On an Apple Silicon Mac, use `arm64-v8a` instead of `x86_64` in both places. Setmate was tested on this Android 15 Google APIs image.

**Or a phone:** on the phone, open **Settings › About phone** and tap **Build number** seven times to unlock **Developer options**, turn on **USB debugging** there, connect the phone by USB and allow the computer when asked.

Either way, `adb devices` (in `<sdk>/platform-tools/`) should now list one device.

### 4. Get the code

```
git clone https://github.com/FaFa0712/SetMate.git
cd SetMate
```

All the commands below run from this `SetMate` folder. The first build downloads Gradle, the libraries and Node.js, which takes a few minutes; later builds are much faster.

## Run the Android app

With the emulator running or the phone connected:

```
./gradlew :androidApp:installDebug
```

This builds the app and installs it. Open **Setmate** from the app drawer, or start it from the terminal:

```
adb shell am start -n app.setmate/.MainActivity
```

**You should see** the Setmate login screen, with **Log in** and **Create an account**. The app needs an internet connection the first time (accounts, posts and the exercise animations come from the live Firebase project).

**From Android Studio:** open the `SetMate` folder, wait for the Gradle sync to finish, pick the **androidApp** run configuration and your device, and press **Run**. If Android Studio says the Android Gradle Plugin (9.5.3) is too new for it, update Android Studio or use the command above, which always works.

**To get an APK file instead:**

| Build | Command | APK |
| ----- | ------- | --- |
| Debug | `./gradlew :androidApp:assembleDebug` | `androidApp/build/outputs/apk/debug/androidApp-debug.apk` |
| Release (shrunk by R8) | `./gradlew :androidApp:assembleRelease` | `androidApp/build/outputs/apk/release/androidApp-release.apk` |
| Staging (release build that can point at the local emulators) | `./gradlew :androidApp:assembleStaging` | `androidApp/build/outputs/apk/staging/androidApp-staging.apk` |

Install an APK with `adb install -r <file>.apk`, or copy it to a phone and open it there (Android asks once to allow installing from that source). All three builds are signed with the standard Android debug key, which Gradle creates automatically, so anyone can build them and each installs over the others.

## Run the web app

```
./gradlew :shared:wasmJsBrowserProductionRun
```

This compiles the app to WebAssembly, builds the Kotlin/JS service worker, and serves both at **http://localhost:8080** until you press Ctrl+C. Open that address in a [current browser](#what-you-need).

**You should see** a short loading screen, then the Setmate login screen. It uses the same live database as https://setmate.web.app, so accounts made in either place work in both.

`./gradlew :shared:wasmJsBrowserDevelopmentRun` does the same with a faster, unoptimised build.

**To build the files for hosting:**

```
./gradlew :shared:wasmJsBrowserDistribution
```

The finished site is in `shared/build/dist/wasmJs/productionExecutable/` (`index.html`, `setmate.js`, `sw.js`, the `.wasm` files, the fonts and the exercise animations). It must be served over HTTP; opening `index.html` straight from the disk doesn't work. The Firebase Hosting emulator in [Run everything locally](#run-everything-locally-with-the-firebase-emulators) serves exactly this folder.

## Run the tests

```
./gradlew :shared:testAndroidHostTest
```

This runs the 32 shared tests in `shared/src/commonTest/`: calorie targets, search with and without accents, colours, weekly challenges, personal records, progress per exercise, food search, and reading older stored documents. The command ends with `BUILD SUCCESSFUL`, and the reports are in `shared/build/reports/tests/` and `shared/build/test-results/`. They run on your computer's JVM, so they need the Android SDK from [step 2](#2-android-sdk-android-app-and-tests) but no device or emulator.

## Try the key features

This takes about 10 minutes. Use two accounts to see everything, ideally **account A on the web and account B on Android**, which also shows both platforms working together live. With only a browser, use a normal window for A and a private window for B: each keeps its own login.

1. **Create the accounts.** Tap **Create an account** on both, with a different username each (for example `judge_a` and `judge_b`).
   *You should see* the **Feed**, with workouts from the demo people.
2. **Feed.** React to a post with 💪, 🔥 or 👏, open its comments and add one, and tap **Send yours** to answer the post with a workout of your own. Tap **Follow** on someone, then switch from **Everyone** to **Following**. Search the feed (*Search workouts, exercises or people*) for `squat` or a demo person's name.
   *You should see* the reaction count change, your comment appear, and only followed people under **Following**.
3. **Exercise guide.** Tap an exercise on any post, for example *Goblet squat*.
   *You should see* form tips and an animation (exercises without one say "No animation yet").
4. **Post a public workout.** Tap the **+** button and keep **Public**. Give it a name, type `sq` and pick a squat, set the sets, reps and weight, and add a second exercise. Fill in **What is it good for?** and tick a body part under **Go easy if you have an injury in**, for example *Knees*. Tap **Post workout**.
   *You should see* the post at the top of the Feed, and account B sees it too.
5. **Save a private workout.** Tap **+** again and choose **Private**. Add exercises, **Notes** and the day you trained, then **Save private workout**.
   *You should see* that it doesn't appear in the Feed. Each exercise you add starts from what you did last time.
6. **Progress.** On **Profile**, open **Progress**.
   *You should see* every exercise you've logged (public and private), each with a chart and the change since last time. **My workouts** lists both kinds together. **Supplements** on the same page keeps a list of what you take.
7. **Food.** On **Food**, add something you ate to a meal. Search works without accents: `mamaliga` finds *mămăligă*. Remove the entry and tap **Undo**. Open **My targets** and fill in your body stats, training and goal.
   *You should see* the calorie and macro rings fill up against your daily target.
8. **Buddies, live on both platforms.** On A, go to **Buddies › Group**, search B's username under **Find your friends** and tap **Add**. On B, a badge appears on **Buddies** with a **Buddy request**: tap **Accept**.
   *You should see* both screens update by themselves, with no refresh.
9. **Check-ins.** On **Buddies › Calendar**, tap today and **Check in** with a gym photo and a grade, with **Share with my gym buddies** ticked.
   *You should see* the check-in in the other account's **Buddy feed**, where they can reply and grade it. **Group** shows everyone's gym days this week; anyone below the weekly minimum gets that week's challenge.
10. **Settings** (gear icon on **Profile**). Switch between light, dark and auto theme, and look at **Support the app** and the terms. **Delete my account** removes the account and all its data; use it on the test accounts when you're done.

Where each feature lives in the code (all in `shared/src/commonMain/kotlin/app/setmate/`):

| Feature | Screens | Logic and data |
| ------- | ------- | -------------- |
| Sign up, log in, reset password | `ui/AuthScreens.kt` | `data/Repo.kt` |
| Feed, posting, comments, reactions, exercise guide, injury tags | `ui/FeedScreen.kt` | `data/Repo.kt`, `Logic.kt` (search) |
| Food and daily targets | `ui/FoodScreen.kt` | `Logic.kt` (targets), `Content.kt` (foods) |
| Progress and records | `ui/ProgressUi.kt`, `ui/ProfileScreen.kt` | `Logic.kt` |
| Buddies, check-ins, challenges | `ui/BuddiesScreen.kt` | `Logic.kt` (challenges), `data/Repo.kt` |
| Profile and settings | `ui/ProfileScreen.kt` | `AppModel.kt` |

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
- **Add a workout (the + button):** **Public** (posted to the feed, with what it's good for and which injuries to go easy with) or **Private** (only you can see it, saved in your profile, with notes and the day you trained). Type a letter or two to pick exercises, then set sets, reps and weight; each exercise starts from what you did last time
- **Food:** log what you eat per meal from 142 foods in 12 groups (meat and fish, dairy, Romanian food, takeaway, drinks, supplements and more) or add a custom food, with Undo, and calories and protein, carbs and fat rings against your daily target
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

The **Firebase emulators** run Authentication, Firestore and Hosting on your computer, so you can try the app without touching the live data. They need JDK 21, Node.js and the Firebase CLI (`npm install -g firebase-tools`; no Firebase login is needed for this). Stop anything else that uses port 8080 first, such as `wasmJsBrowserProductionRun`.

```
./gradlew :shared:wasmJsBrowserDistribution
firebase emulators:start --only auth,firestore,hosting --project demo-gimmy
```

- **Web:** open **http://localhost:5000/?emulator**. The `?emulator` switch only works on `localhost` and is remembered for the browser tab.
- **Android emulator:** install a debug or staging build, then run `adb shell run-as app.setmate touch files/use-emulator` and restart the app. It then talks to the emulators on your computer (`10.0.2.2`). Release builds ignore this. To go back to the live data, run `adb shell run-as app.setmate rm files/use-emulator` and restart the app.

The emulator dashboard (accounts and data) is at http://localhost:4000. The emulators start empty (no demo people) and wipe their data when you stop them.

## Troubleshooting

| Problem | Fix |
| ------- | --- |
| `./gradlew: Permission denied` (macOS, Linux) | Run `chmod +x gradlew` once. |
| `SDK location not found` | Set `ANDROID_HOME`, or add `sdk.dir=...` to `local.properties` ([step 2](#2-android-sdk-android-app-and-tests)). |
| An error about a missing Android platform or build-tools, or unaccepted licences | Run `sdkmanager --licenses`, then `sdkmanager "platforms;android-37.2" "build-tools;36.0.0"`. |
| Gradle complains about the Java version | `java -version` must say 21. Point `JAVA_HOME` at a JDK 21 and open a new terminal. |
| `adb` or `sdkmanager` not found | Use the full path (`<sdk>/platform-tools/adb`, `<sdk>/cmdline-tools/latest/bin/sdkmanager`) or add those folders to your `PATH`. |
| `installDebug` says no connected devices | Start the emulator or connect the phone first; `adb devices` must list it as `device`, not `unauthorized` (accept the prompt on the phone). |
| The web server won't start on port 8080 | Something else uses the port (for example the Firestore emulator); stop it and run the command again. |
| The page says the browser is too old | Use Chrome or Edge 119+, Firefox 120+ or Safari 18.2+. |
| Gradle runs out of memory | Close other large programs; Gradle may use up to 4 GB. |
| The first build seems stuck | It's downloading Gradle, the libraries and Node.js; give it a few minutes. |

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
- Calorie targets are estimates (Mifflin-St Jeor formula), not medical advice. Injury tags on workouts are friendly tips, not medical advice either.
- Only your name and username are searchable; check-ins are seen only by buddies, and only the ones you share; private workouts are seen only by you.

## License and credits

Setmate's code is released under the **MIT License**: see [`LICENSE`](LICENSE).

These third-party assets keep their own licences and are **not** covered by the MIT License:

- **Archivo** and **Archivo Expanded** fonts in `shared/src/commonMain/composeResources/font/`: © 2020 The Archivo Project Authors, under the SIL Open Font License 1.1 (full text in `shared/src/commonMain/composeResources/files/archivo-ofl.txt`).
- **Exercise animations** in `web/exercises/`: by VitalAnimations, used under licence (see [`web/exercises/README.md`](web/exercises/README.md)).

The app also uses Firebase, Compose Multiplatform, kotlinx.coroutines, kotlinx-browser and AndroidX as libraries, each under its own licence.
