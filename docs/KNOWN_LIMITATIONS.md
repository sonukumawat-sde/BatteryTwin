# Known limitations and roadmap

- Android vendors expose different combinations of current, voltage, remaining charge and remaining energy. The UI marks readings unavailable when Android lacks them. Pack capacity and component power can depend on engineering assumptions.
- Component demand is modeled globally. BatteryTwin has no privileged CPU/GPU counters, per-process power attribution, direct radio control or unrestricted access to settings. Optional app usage reports duration without attributing battery drain to an app.
- Monitoring and predictive alerts run while the activity is resumed. A mission's wall-clock schedule survives restart, but gaps cannot establish actual task completion or validate forecast accuracy. The current mission editor starts the clock on demand and supports one explicit charging break.
- Prediction accuracy needs uninterrupted comparable observations. Charging routine insight learns the hour of recurrent observed charger connections. It does not infer an entire daily workload or charging end schedule.
- The parser handles a bounded activity vocabulary, ordinary durations, explicit overlaps and common sequential connectors. Review every parsed task before starting. Use the manual editor for complex language or charging assumptions.
- Benchmark values estimate projected differences. Controlled physical-device trials would be needed to establish battery savings, forecast error distributions and BatteryTwin's own monitoring overhead.
- Automatic brightness depends on user consent, manual brightness mode and Android write-settings access. Lock screen, adaptive brightness and vendor settings may limit control or restoration.
- The debug APK uses the standard Android debug key. Android 8.0 is the declared minimum. Instrumented verification uses the SDK image available in the development environment. See the test report for device coverage.

Future iterations can collect controlled calibration traces, extend observation contexts, add richer routine estimates, validate more physical devices and prepare a production signing workflow under the repository owner's control.
