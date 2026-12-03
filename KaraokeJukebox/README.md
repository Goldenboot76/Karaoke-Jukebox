# Karaoke Jukebox for Android / Android TV

A native Android project for turning an Android phone, tablet, Android TV or Android TV box into a USB-based karaoke jukebox.

## Included in this build
- Choose the top-level karaoke folder on a USB drive using Android's Storage Access Framework.
- Recursively scan video files; the first folder level is used as the category.
- Supports MP4, MKV, AVI, MOV, WEBM, 3GP, MPEG and MPG (actual codec support depends on the device).
- Assign five-digit song codes and retain them for the same document URI across rescans, including when new videos are added.
- Dedicated numeric keypad with 0–9, clear and backspace, plus direct code entry and Play Code.
- Search by title, code or category.
- Browse categories and song listings.
- In-app playback using AndroidX Media3 ExoPlayer.
- Add songs to queue, play a queued song, and automatically advance when a song ends.
- Large touch/focusable controls intended to work with Android TV remotes as well as touchscreens.
- Remembers the selected USB folder permission where the device supports persistent SAF permissions.

## Build an APK
1. Install Android Studio and Android SDK Platform 35.
2. Open this `KaraokeJukebox` folder in Android Studio.
3. Allow Gradle sync and dependency downloads.
4. Select a connected Android device / Android TV target and press Run, or choose **Build > Build APK(s)**.
5. The debug APK is normally created at `app/build/outputs/apk/debug/app-debug.apk`.

## First use
1. Connect the USB drive. For a phone/tablet, use a compatible USB-C OTG adapter if needed.
2. Launch Karaoke Jukebox and select **SELECT USB FOLDER**.
3. Choose the top-level folder containing your category folders and grant access.
4. Search for a song, browse a category, or enter its five-digit code using the keypad.
5. Add songs to the queue; the next queued song starts when the current video ends.

## Notes / limitations
- This is Android source code, not a compiled or device-tested APK. Build and test it on your target Android TV and phone/tablet.
- Android TV brands differ in USB filesystem support and file-picker behavior. If the TV picker cannot expose the USB drive, test with another file manager/device or use an OTG-capable phone/tablet.
- Playback depends on device-supported codecs. MP4 with H.264 video and AAC audio is the safest broad-compatibility format; some AVI/MKV encodings may not play.
- Song codes are stored against the Android document URI for each file. They should remain stable when rescanning the same selected USB folder. Formatting/replacing the USB, selecting the same media through a different document-provider URI, or clearing app data can result in new codes.
- This version uses the first-level folder as the category; nested subfolders stay within that category.

## Build the APK in GitHub Actions (no Android Studio required)

This project includes `.github/workflows/build-apk.yml` to build a debug APK in GitHub's hosted build environment.

1. Create a GitHub account if you do not already have one.
2. Create a new repository named `KaraokeJukebox`.
3. Extract this ZIP and upload the **contents** of the `KaraokeJukebox` folder to the repository (keep the `.github` folder).
4. Open the repository's **Actions** tab and select **Build Karaoke Jukebox APK**.
5. Choose **Run workflow** if it has not started automatically, then wait for the run to finish successfully.
6. Open the completed workflow run. Under **Artifacts**, download `Karaoke-Jukebox-debug-APK`.
7. Extract the downloaded artifact; it contains `app-debug.apk`. Transfer that APK to your Android phone/tablet/TV and install it.

The workflow produces an unsigned debug APK suitable for testing/sideloading, not a Play Store release. It has not been device-tested; USB access and video codec compatibility must be checked on your hardware.
