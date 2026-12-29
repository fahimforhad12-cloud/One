# Sawari

A home screen for Android car head units (Android 6 and newer). Your car stands on a lit horizon, the sky
follows the time of day, and every start greets you by name.

- **Welcome** when the unit starts or wakes: the light spreads, the headlights come on, "Welcome Fahim",
  with a chime and a spoken greeting, or your own audio (first 20 seconds).
- **Goodbye** when the power goes, with the time and distance of the drive. The unit must stay on for a few
  seconds after the key; many do not.
- **Speed and trip** from GPS. They keep counting while another app is open.
- **Now playing** and controls for any music app.
- **Maps, Phone, Music, Apps** buttons. Hold one of the first three to put another app there.
- Your own car picture, or the drawn car in seven colours.
- Fits 7-inch to wide 12.3-inch screens, landscape or portrait. No internet, accounts or tracking.

## Install

1. Copy the APK to a USB stick, open it on the head unit and allow installing from that source.
2. Press Home and choose **Sawari**, then **Always**.
3. In **Settings**, work through "Set up this unit": home screen, GPS, music controls.

On Android 13 and newer, music control may be greyed out for apps installed from a file. Open Android's
page for Sawari, tap the three dots, then "Allow restricted settings".

To go back, choose the old home app in Android's settings or uninstall Sawari.

A car picture looks best as a PNG with the background removed, taken from the side.

## Build

Needs JDK 17+ and the Android SDK (`ANDROID_HOME`, platform 35).

    ./gradlew assembleRelease testDebugUnitTest lintRelease

The APK is written to `app/build/outputs/apk/release/`. It is signed with `app/shared-test.keystore`, whose
password is in the build file. Replace that key before selling or publishing the app.

## Code

| File | What it does |
| --- | --- |
| `SawariApp` | Decides when the car was started or switched off |
| `StageView`, `CarArt` | Sky, road, car, and the welcome and goodbye |
| `HomeActivity` | Clock, speed, music and buttons |
| `Drive`, `Media`, `Sounds` | GPS, now playing, audio |
| `Logic` | Start, trip and formatting rules, covered by `LogicTest` |

Not built yet: engine data over OBD, and a map on the home screen.

The Saira font is used under the SIL Open Font License (`app/src/main/assets/SAIRA-FONT-LICENSE.txt`).
