# Device API support

| Input | Android source and unit | Fallback |
| --- | --- | --- |
| Charge percentage and charging state | Sticky ACTION_BATTERY_CHANGED, level / scale, plug and status extras | Check BATTERY_PROPERTY_CAPACITY for percentage. Missing values remain unavailable. |
| Temperature and voltage | Broadcast tenths °C and mV | Convert to °C and V and reject out-of-range values. |
| Instant and average current | BatteryManager µA | Reject unsupported integer sentinel. Preserve signed mA. |
| Remaining charge and energy | Charge counter µAh and energy counter nWh | Convert to mAh and Wh. Only plausible positive counters inform capacity. |
| Thermal and power | PowerManager interactive, saver and API 29+ thermal severity | Show unavailable when the OS cannot supply severity. |
| Display context | Settings.System brightness | A missing setting suppresses brightness proposals. |
| Connectivity | ConnectivityManager active NetworkCapabilities | Offline remains a valid condition. Wi-Fi RSSI appears only when available. |
| Foreground app time | UsageStatsManager with optional usage-access app-op | Empty or denied states preserve core workflows. |
| Settings writes | Settings.System.canWrite, official settings screens | Explain unavailable actions and preserve restoration records. |
| Alerts | NotificationChannel, platform permission on Android 13+ | Opt-in only. Core planning remains available. |
| Export | ACTION_CREATE_DOCUMENT through Activity Result APIs | User selects destination or cancels. |

Current sign, OEM counter availability, RSSI visibility and adaptive brightness behavior vary by device. The CPU, GPU, radio and sensor contributions shown on Twin come from workload profiles. Android does not expose reliable universal component power meters to this app.
