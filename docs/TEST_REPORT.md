# Test report

## Build and test environment

Windows 11, Eclipse Temurin 17, Android SDK 35, Gradle wrapper 8.13, Android Gradle Plugin 8.9.1, Kotlin 2.1.0 and Material 3. The isolated BatteryTwinQA emulator used the installed Android 17 / API 37 SDK image. Its telemetry came from Android framework APIs operating inside the emulator.

## Commands

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat assembleRelease
apksigner verify --verbose app\build\outputs\apk\debug\app-debug.apk
```

- JVM suite covers 13 energy, parsing, calibration and policy checks. Detailed results are under `app/build/test-results/testDebugUnitTest/`.
- Android Lint reports to `app/build/reports/lint-results-debug.html`. Its dependency and target API recommendations should be reviewed before public distribution.
- The instrumented workflow covers onboarding, navigation, manual scenario changes, parsing, mission pause/reopen/resume, sampling apply and restore, CSV save and completion history. Reports are under `app/build/reports/androidTests/connected/debug/`.
- A debug-signed APK installs through ADB. Source and tests use the project Gradle wrapper.

## Physical phone validation pending

ADB exposed the test emulator only during development. Use the installation commands in the [README](../README.md) on a connected Android 8.0+ phone.

1. Open Home, wait for a reading and compare charge with Android's battery UI. Unplug the phone and confirm that charging state updates. Unsupported counters should read **Unavailable**.
2. Open Mission, parse “Navigation for 45 minutes then music for 20 minutes” and verify the resulting offsets. Edit duration, set a reserve and compare a what-if brightness change. Open Benchmark and confirm the chosen CSV exists.
3. Start and pause the mission, reopen BatteryTwin and resume. Finish it and confirm the observed result appears under Insights.
4. Check permission denial first. For the optional brightness test, allow the action, turn off adaptive brightness on the phone, grant Android system settings access, then verify the proposed adjustment and restore from Optimize. Test timeout only on a nonessential schedule.
5. Enable notifications and verify delivery during a foreground at-risk mission. Check behavior after granting and revoking optional usage access.
6. Let a comparable unplugged session run for at least 15 minutes with BatteryTwin visible to evaluate whether the device provides a usable match. Verify longer-term charging routine and measured energy accuracy using real device observations.
