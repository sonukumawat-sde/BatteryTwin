# SNH'26 App Development presentation

## Basic information

**BatteryTwin — Predictive Battery Intelligence**  
Participant: [Participant name]  
Project ID: [Project ID]  
Track: App Development

## Problem and context

A traveller needs navigation and a recording session before the next charging stop. A charge percentage offers little guidance about that workload. The decision is whether to keep the schedule, adjust it or charge earlier. The same question matters to field staff and commuters who rely on their phones to finish a task.

## Solution overview

BatteryTwin reads Android's battery state and builds a local energy budget. Editable activity profiles and a shared-load model estimate the mission's energy demand. The user can change one assumption, inspect reserve risk and compare matched scenarios. Each actual control action requires permission and an eligible setting.

## App development details

Native Android for API 26+, Kotlin, Jetpack Compose and Material 3. Android battery, power, network and settings APIs supply device context. A pure Kotlin domain engine handles calculations. SQLite stores summarized observations and forecast matches. Preferences preserve mission state. The Android app has no account requirement or backend service. The Gradle wrapper produces a debug-signed APK.

## Impact and demonstration

Show the live dashboard, parse a mission, vary a scenario, apply and restore an allowed action, then export a matched benchmark. A user can evaluate possible reserve shortfalls before leaving a charger. Measured readings, assumed component watts and projected savings are visibly distinguished. Physical validation and longer-term forecast accuracy require device observations.

[Official submission format](https://snh.hiringspectov.com/submission/format/)
