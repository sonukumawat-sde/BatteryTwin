# BatteryTwin — Predictive Battery Intelligence

BatteryTwin helps an Android user decide whether a planned sequence of activities fits the energy available before the next charger. A traveller can combine navigation and photography, protect a reserve, and compare the projected outcome before changing a device setting.

## Run on a phone

Use Android 8.0 or newer (API 26+). Enable Developer options and USB debugging, connect a data-capable USB cable, unlock the phone and approve the RSA prompt. From the project root in PowerShell run:

```powershell
adb devices -l
.\gradlew.bat assembleDebug
adb -d install -r .\app\build\outputs\apk\debug\app-debug.apk
adb -d shell am start -n dev.batterytwin/.MainActivity
```

Use `adb -s SERIAL` in place of `adb -d` if several phones are connected. An unauthorized entry needs approval on the phone. With no entry, check the USB connection and the device manufacturer's Windows USB driver. Android Studio can also open the repository root and run the app module. The debug APK is signed locally for testing.

## Build prerequisites

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set JAVA_HOME and ANDROID_HOME to their local installations. The wrapper pins Gradle 8.13, Android Gradle Plugin 8.9.1 and Kotlin 2.1.0. Compose uses the Kotlin Compose plugin and Compose BOM 2024.09.00. Initial dependency resolution needs access to Google Maven and Maven Central. The installed app works offline.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
.\gradlew.bat connectedDebugAndroidTest
```

Use a dedicated emulator for instrumentation. The workflow test creates and completes a mission and exercises the app's sampling setting. Debug output is `app/build/outputs/apk/debug/app-debug.apk`. The project does not include production signing credentials.

## Walk through BatteryTwin

| Destination | Workflow |
| --- | --- |
| Home | Read live state of charge, temperature, voltage and available discharge metrics. Inspect recent observations and start planning. |
| Twin | Inspect capacity provenance, learned power and component assumptions. Forecast a selected workload for 1, 3, 6 or 12 hours. |
| Mission | Type “Navigation for 45 minutes then music for 20 minutes” or add tasks manually. Adjust offsets for overlap, priorities, intensity, reserve, next charger and charging breaks. Start, pause, resume and finish a persistent mission. |
| Simulator | Change future duration, brightness, compute, radio, sensor demand or charging assumptions. Inspect the recalculated trajectory. |
| Optimize | Compare ranked display changes, adjust permitted sampling or timeout, restore settings, and inspect the action log. |
| Benchmark | Compare matched baseline and proposed scenarios, then export assumptions and calculated results through Android's document picker. |
| Insights | Examine historical charge, temperature, sampled power, charging patterns, optional app time, matched prediction error and mission results. |
| Settings | Configure optional permissions, display floor, automation, alerts, known capacity, reserve, retention and history deletion. |

## How the model works

Android APIs supply the observations. A pure Kotlin model converts current and voltage to discharge watts, estimates available watt-hours and integrates workload demand over task boundaries. Shared display and baseline loads enter each segment once. Bounded calibration uses valid discharge intervals. The simulator and optimizer reuse the same engine as the mission screen. Predicted savings and readiness are model outputs. Device-specific accuracy appears only after comparable forecast targets have actual observations.

## Privacy and permissions

Data stays in app-private SQLite and preferences. There is no login, backend, analytics SDK or internet permission. The network-state permission identifies transport. Usage access is optional for app-time aggregates. System settings access enables explicitly allowed display changes. Notification access enables foreground mission alerts. The app restores a setting only when it still has the value it applied. Export creates a user-selected document. System backups are disabled.

## Project guide

- [Architecture and data flow](docs/ARCHITECTURE.md)
- [Energy model, calibration and scoring](docs/PREDICTION_ENGINE.md)
- [Android APIs and fallback behavior](docs/DEVICE_API_SUPPORT.md)
- [Optimization consent and restoration](docs/OPTIMIZATION_POLICY.md)
- [Database and retention](docs/DATABASE_SCHEMA.md)
- [Test results and phone checklist](docs/TEST_REPORT.md)
- [Requirement traceability and judging criteria](docs/HACKATHON_CRITERIA.md)
- [Limitations and roadmap](docs/KNOWN_LIMITATIONS.md)
- [Development progress](docs/PROGRESS.md)
- [Presentation content](docs/PPT_CONTENT.md), [demo script](docs/DEMO_VIDEO_SCRIPT.md) and [interview preparation](docs/TECHNICAL_INTERVIEW_QA.md)
- [Editable SNH'26 presentation](docs/BatteryTwin-SNH26.pptx) and [Android emulator dashboard capture](docs/screenshots/home-emulator.png)
- [Third-party components and AI disclosure](docs/AI_DISCLOSURE.md)
