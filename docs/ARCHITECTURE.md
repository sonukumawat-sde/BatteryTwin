# Architecture

BatteryTwin is a single native Android app module. It runs entirely inside the application process. MainActivity owns interactive lifecycle sampling. TwinState retains UI state across rotations, coordinates persistence and exposes immutable samples and derived forecasts to Compose.

```mermaid
flowchart LR
    A[Android framework] --> D[Device adapter]
    D --> V[TwinState]
    V --> E[Pure Kotlin energy engine]
    E --> U[Compose screens]
    U --> P[Mission and consent preferences]
    P --> V
    V --> H[(Private SQLite history)]
    H --> U
    V --> C[Verified device controls]
    C --> A
```

Source is under `app/src/main/java/dev/batterytwin`. The domain package has no Android imports. Device converts nullable framework data to one timestamped sample. History performs transactional retention and forecast matching. Controls owns notification and reversible setting writes. PlanStore serializes bounded plans as JSON and persists running mission timestamps. UI files cover the dashboard, twin, planner, simulator, settings, insights and benchmark.

The display refresh loop is canceled when the activity pauses. Storage reads and periodic sampling use coroutines. The app stores a summarized battery row about once a minute and on observed charger transitions. System special permissions are rechecked on resume. The clock advances a running mission across process restarts. Sampling and alerts resume when the app becomes visible.
