# Infinite Stairs Macro (Android)

Android accessibility-based tap helper with a floating control panel. The target is up to 50 tap attempts per second (20 ms interval); actual rate depends on Android accessibility dispatch timing and the device/game.

## Build

The GitHub Actions workflow builds a debug APK on pushes to main. Download it from the workflow run's Artifacts section.

## Install and use

1. Install the APK.
2. Open the app and grant "Display over other apps" permission.
3. Enable the app's accessibility service in Android Settings > Accessibility > Installed apps/services.
4. Return to the app, start the floating panel, open the game, and use Start/Stop.

This app only sends taps while you explicitly start it. Stop immediately if the game behaves unexpectedly.


Build automation is configured in `.github/workflows/build-apk.yml`.


AI preview: on-device screenshot analysis prototype; it is experimental and needs real-game validation.


AI screenshot analysis polling interval: 100 ms (0.1 seconds). This is a target interval; actual cadence depends on screenshot processing and device performance.
