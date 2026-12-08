# Local storage

Android SQLiteOpenHelper owns schema version 1. Tables use integer primary keys for timestamp/range lookups. No historical schema has been shipped. An unsupported schema upgrade fails explicitly and preserves data.

| Table | Stored fields and purpose |
| --- | --- |
| readings | Timestamp key, level %, temperature °C, estimated discharge W, plug state, voltage V, current mA and charger source. Missing numeric values use SQL NULL. |
| predictions | Target timestamp key, creation time, starting level, predicted level, matched actual, network/display context, model version and uncertainty width. |
| audits | Identifier, timestamp, setting, previous and proposed values, status, and reason including mission and projected impact when known. |
| results | Completion time and human-readable mission outcome with starting, actual and expected charge. |

App-private SharedPreferences hold the editable plan and tasks as bounded JSON, charging break, run timestamps, calibration factor, smoothed watts, counts and settings. Optional usage aggregates are queried from Android for the selected range. They are not copied to an external database.

Telemetry summary, prediction matching and retention share a transaction. Retention options are 7, 30 or 90 days. Active restore records survive pruning. Confirmed deletion clears history and calibration and retains settings, the editable mission and records required to restore applied changes.
