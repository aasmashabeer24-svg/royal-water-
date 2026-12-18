# Royal Water Sort - Kotlin + Jetpack Compose

Pure native Android (Kotlin, Compose, Material 3, Coroutines, DataStore, Google Mobile Ads).
Package: `com.arshad.royalwatersort` | minSdk 24 | targetSdk 35 | portrait only.

## Project structure

```
RoyalWaterSort/
├── settings.gradle.kts
├── build.gradle.kts                  (AGP 8.7.3, Kotlin 2.1.0)
├── gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper (Gradle 8.11.1)
└── app/
    ├── build.gradle.kts              (dependencies, R8 shrinking, release signing)
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml       (AdMob TEST App ID, portrait)
        ├── res/                      (theme, adaptive icon, launcher icons)
        └── java/com/arshad/royalwatersort/
            ├── MainActivity.kt       (entry point + navigation + settings / daily reward)
            ├── ads/AdManager.kt      (App Open, Banner, Interstitial, Rewarded)
            ├── audio/SoundManager.kt (synthesised SFX + haptics)
            ├── data/GamePrefs.kt     (DataStore: level, stars, coins, sound, vibration...)
            ├── game/Bottle.kt        (bottle model, pour rules, win check, colors)
            ├── game/LevelGenerator.kt(reverse-pour generator + solver for hints)
            ├── game/GameViewModel.kt (game state, undo, hint, lock/unlock, +bottle)
            └── ui/
                ├── theme/Theme.kt
                ├── components/BottleView.kt  (glass bottle, gradient water, crown)
                ├── components/Components.kt  (buttons, background, confetti, dialogs, icons)
                └── screens/
                    ├── SplashScreen.kt
                    ├── HomeScreen.kt         (+ Daily Reward dialog)
                    ├── LevelMapScreen.kt
                    ├── GameScreen.kt         (board, pour animation, Level Complete, popups)
                    └── Dialogs.kt            (Settings, How to Play)
```

## 1. Open in Android Studio
1. Unzip the project.
2. Android Studio -> **File > Open** -> select the `RoyalWaterSort` folder (the one with `settings.gradle.kts`).
3. Wait for **Gradle Sync** to finish (first time downloads Gradle 8.11.1 and libraries; needs internet).
4. If Studio offers the "AGP Upgrade Assistant", you can skip it. The pinned versions work as-is.
5. If it asks for a JDK, choose the bundled **JetBrains Runtime (JBR) 17 or 21** (Settings > Build Tools > Gradle > Gradle JDK).

## 2. Run on your phone
1. Phone: **Settings > About phone** -> tap **Build number** 7 times -> Developer options ON.
2. **Developer options > USB debugging** ON. Connect USB cable, accept the "Allow USB debugging" prompt.
3. In Studio pick your phone in the device dropdown, press **Run ▶**.
   (Wireless: Developer options > Wireless debugging, then Studio > Device Manager > Pair Devices Using Wi-Fi.)

## 3. Test ads
- The project uses Google's TEST IDs only (App ID in the manifest + 4 test ad units in `AdManager.kt`). Test ads show a "Test Ad" label.
- **Rewarded:** start Level 3 (Hard) -> tap a locked bottle -> Watch Ad -> close after the reward -> only that bottle unlocks. Tap the other locked bottle -> needs a second ad.
- **Undo:** make 2 moves -> Undo (free) -> Undo again (rewarded ad).
- **+Bottle:** tap +Bottle -> ad -> 1 extra bottle; second tap says "Max 1".
- **Interstitial:** win 3 levels -> on the 3rd Level Complete tap Next.
- **Banner:** bottom of Home and Game screens.
- **App Open:** never on the first install session. Close the app fully and reopen -> it can show (max once per 4 hours).
  To retest quickly: Settings > Apps > Royal Water Sort > Storage > Clear data, open once (first session, no ad), close fully, reopen.
- **Airplane mode:** the game must stay fully playable; ad buttons just show "Ad not ready".
- Logcat filter `Ads` shows load errors and your test-device hash.

## 4. Switch to REAL ads (only for the store build)
1. AdMob: create the app + 4 ad units (App open, Banner, Interstitial, Rewarded).
2. `AndroidManifest.xml`: replace `ca-app-pub-3940256099942544~3347511713` with your real App ID.
3. `AdManager.kt` -> `RealIds`: paste your 4 real ad unit IDs, then set `USE_TEST_ADS = false`.
4. Never click your own real ads. Test with real IDs only on a registered test device
   (uncomment `setTestDeviceIds` in `AdManager.initialize`).
5. For EU/UK users, set up a consent message in AdMob > Privacy & messaging (UMP).

**Important for APKPure / Aptoide:** AdMob gives full ad serving only to apps linked to a store it supports
(Google Play, Amazon Appstore, Samsung Galaxy Store, Xiaomi GetApps, OPPO, VIVO). Apps listed only in other
stores get *limited ad serving*. Publish the same package name on at least one supported store and link it in AdMob.

## 5. Build a signed APK / AAB
1. **Build > Generate Signed App Bundle or APK**.
2. Choose **APK** (for APKPure / Aptoide) or **Android App Bundle** (for Google Play).
3. **Create new...** keystore: save the `.jks` file somewhere safe, set passwords, alias `royal`, validity 25+ years.
   BACK IT UP. You need the same key for every future update.
4. Select **release** build variant -> **Create**.
5. Output: `app/release/app-release.apk` (or `.aab`).
6. Before each update increase `versionCode` (and `versionName`) in `app/build.gradle.kts`.

Optional command-line signing: create `keystore.properties` in the project root (it is git-ignored):
```
storeFile=royal-release.jks
storePassword=YOUR_PASSWORD
keyAlias=royal
keyPassword=YOUR_PASSWORD
```
then run `./gradlew assembleRelease` (APK) or `./gradlew bundleRelease` (AAB).

## 6. Upload
- **APKPure:** developer console -> upload `app-release.apk`, icon (512x512), 4-8 portrait screenshots, description.
- **Aptoide:** Aptoide Connect / uploader -> upload the same signed APK and store listing.
- Use the same keystore on every store so users can update.

## Notes
- Levels are generated on the device with reverse pouring from the solved state and then double-checked by a solver,
  so every level is solvable using only the open bottles. Level N is always the same board.
- Sounds are synthesised in code at first launch, so no audio files and a small APK.
- Release builds use R8 shrinking (`isMinifyEnabled` + `isShrinkResources`).
