# Level

A simple bubble level for Android. No ads, no tracking, and no permissions at all — not even network access.

- **Hold an edge of the phone against something** (portrait or landscape) to see how far it is from level, in degrees, with a tube vial like a traditional spirit level. The same reading tells you if a side edge is plumb.
- **Lay the phone flat** and it switches to a round bull's-eye vial showing tilt in both directions.
- The reading turns green and says **Level** within 0.25°.
- **Calibrate** if your phone's sensor reads slightly off: put it on a surface you know is level, tap Calibrate, and that reading becomes 0°. **Reset** removes calibration.

## Install

1. On your phone, open the [latest release](https://github.com/solutions418/bubble-level/releases/latest) and download `bubble-level-*.apk`.
2. Open the downloaded file. Android will ask you to allow your browser (or Files app) to install unknown apps — allow it for that app, then go back and tap **Install**.
3. If Google Play Protect warns that it doesn't recognise the app, choose **Install anyway** (it only says this because the app isn't from the Play Store).

Updates install over the old version as long as they are signed with the same key.

Requires Android 8.0 or newer.

## Build from source

Needs JDK 17+ and the Android SDK (platform 36).

```
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. Release signing is read from
`~/.android-keys/bubble-level.properties` (keys `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`); without that file the release APK is unsigned.

## License

GNU General Public License v3.0 or later — see [LICENSE](LICENSE).
