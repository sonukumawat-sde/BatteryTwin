# BatteryTwin engineering guide

Build a native Kotlin application with Jetpack Compose and Material 3. Keep user-facing text and code in English and discuss development in simple Hinglish.

- Read the affected domain, data and UI packages before editing. Keep energy calculations pure Kotlin.
- Use Android-reported measurements with explicit units. Preserve null for missing, stale or contradictory inputs. Keep test fixtures in test sources.
- Label forecast assumptions, confidence and projected savings. Preserve essential activities in every scenario.
- Require explicit consent for device settings, snapshot the original values and respect intervening manual changes.
- Keep personal history on device. Never commit device exports, keystores, local.properties or generated caches.
- Verify each phase using the project Gradle wrapper. Run testDebugUnitTest, lintDebug and assembleDebug before delivery. Record hardware validation separately from JVM or emulator tests.
