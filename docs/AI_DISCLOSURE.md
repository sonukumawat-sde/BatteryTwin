# Development and third-party components

Codex assisted with native Kotlin implementation, engineering priors, interface design, tests, debugging and technical writing. Android supplies the device observations. No cloud AI model participates in telemetry, parsing or forecasting at runtime.

The build uses Gradle and its generated wrapper, Android Gradle Plugin, Kotlin and Kotlin coroutines. The UI uses AndroidX Activity, Jetpack Compose and Material 3. Android supplies SQLite, system settings, notifications and the document picker. JUnit and AndroidX Test run the automated checks. The Google and Maven Central artifacts retain their upstream notices. Gradle wrapper scripts retain their license headers. Android SDK components are governed by their SDK terms.

Project-specific code, model assumptions, design and documentation are in this repository. The owner can select a project redistribution license before a public release. Production signing keys, device exports and user telemetry do not belong in source control.
