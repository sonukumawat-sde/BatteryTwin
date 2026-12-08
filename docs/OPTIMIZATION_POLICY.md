# Optimization policy

All automatic controls default off. Each enabled action has its own switch. A foreground active mission must show reserve risk on two successive evaluations before automation is considered. A five-minute cooldown limits retries. Pausing monitoring resets the consecutive-readings counter.

Brightness candidates use half or all of the mode's target reduction. Mission Priority requests up to eight percentage points, Balanced fifteen, Custom twenty and Endurance thirty. The configured floor always applies. Essential navigation, photography and recording protect at least 100/255. All tasks and durations are preserved. Predicted saved Wh divided by a brightness-change penalty ranks the candidates. Automatic dimming also requires at least 0.02 Wh modeled benefit.

System display actions require Android write-settings permission. Brightness requires manual system brightness mode. Timeout changes are blocked when the remaining plan contains an essential activity. A longer internal sampling interval changes only BatteryTwin. Sampling and timeout savings are unquantified.

The app saves the previous value before its write, reads the device or local preference back and updates the audit status. It keeps outstanding changes available after restart. Restoration compares the current value with the applied value. External edits are preserved. A revoked permission leaves the record available for retry. The user can restore manually or request restoration when the mission finishes. Foreground observation determines when mission completion is detected.
