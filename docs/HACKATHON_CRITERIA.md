# Judging criteria and requirement traceability

| Judging dimension | Demonstration evidence |
| --- | --- |
| Technical implementation (25%) | Trace Android measurements into typed Kotlin samples, reproducible forecasts, retained history and verified reversible settings. |
| Innovation and originality (20%) | Show mission-specific reserve and a matched benchmark that preserves planned essential activities. |
| Problem solving and impact (20%) | Compare task choices before a charging stop and explain when the model predicts a shortfall. |
| User experience (15%) | Show the five-tab Compose interface, contextual optional permissions and useful unavailable states. |
| Scalability and feasibility (10%) | Run locally without servers. Explain bounded retention, hardware variability and foreground monitoring. |
| Presentation and demonstration (10%) | Use the official-format editable deck, timed device script and technical interview notes. |

## Challenge traceability

| Requirement | Implementation | Verification | Limitation |
| --- | --- | --- | --- |
| Real energy monitoring | data/Device.kt, domain/Energy.kt, ui/Dashboard.kt | JVM unit and sign checks, Android runtime dashboard | Hardware readings vary, no fabricated fallback telemetry |
| Workload prediction | domain/Energy.kt and domain/Planner.kt | JVM overlap, sequencing, invalid inputs and parser tests | User-specified plans, engineering component priors |
| Digital twin and forecasting | domain/Energy.kt, TwinState.kt | JVM energy source, physical bounds, charge break, reserve and missing data checks | Capacity prior where needed, accuracy needs observations |
| Future-task scenario | ui/Mission.kt and domain/Energy.kt | Shared engine tests and instrumented scenario navigation | User chooses hypothetical conditions |
| Adaptive resource management | domain/Energy.kt, data/Controls.kt and ui/Management.kt | JVM priority and brightness floor tests, device-side workflow exercises internal sampling | System settings writes and restorations require physical-device permission checks |
| Conventional baseline comparison | domain/Energy.kt, ui/Management.kt | Shared engine inputs, candidate ranking checks and Android export picker workflow | Projected savings, no controlled measured comparison |
| Active mission | data/PlanStore.kt, TwinState.kt, ui/Mission.kt | Remaining task tests and Android restart/persistence workflow | Foreground updates, elapsed time continues across absences |
| Local learning and accuracy | Calibration in domain/Energy.kt, History.kt | JVM rejection, bounds and MAE checks | Long-duration real accuracy pending |
| Routine and history | data/History.kt and ui/Management.kt | Emulator history workflow and local storage checks | Charging starts and optional app time, partial routine modeling |
| Predictive notifications | TwinState.kt and data/Controls.kt | Compile and lint coverage | Permission, delivery and long-run timing require physical validation |
| Debug delivery | Gradle wrapper and app module | Debug build, signature check and emulator install | Production signing requires owner credentials |

Application checks and remaining hardware validation are recorded in [TEST_REPORT.md](TEST_REPORT.md). The judging weights come from the supplied project brief. Presentation sections follow the [official submission format](https://snh.hiringspectov.com/submission/format/).
