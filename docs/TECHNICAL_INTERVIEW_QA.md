# Technical interview notes

1. **Why call this a digital twin?** The app repeatedly updates a computational energy state from the device's reported charge and counters. The same state seeds hypothetical workloads and subsequent observations calibrate demand.
2. **What question does the app answer?** It estimates whether scheduled tasks can finish with a user-selected reserve before a charging opportunity.
3. **Where does charge percentage come from?** The sticky battery broadcast provides level and scale. A valid BatteryManager capacity property can supply a fallback.
4. **How do you avoid false zeroes?** Missing extras, unsupported sentinels and implausible readings become nullable values. A measured zero signed current remains a valid current reading.
5. **What is net discharge power?** Terminal voltage multiplied by the magnitude of negative current in amperes, while unplugged and discharging.
6. **Why exclude charging currents from learning?** Net battery current while charging includes input from the charger. Its magnitude cannot identify workload discharge watts.
7. **How does remaining energy become Wh?** The engine uses the energy counter first, then remaining charge times measured voltage. The fallback multiplies capacity by assumed nominal voltage and state of charge.
8. **What if capacity is unknown?** Settings accepts a known mAh value. The final fallback is a clearly labeled generic prior. Its uncertainty limits practical accuracy.
9. **What does a workload profile contain?** Display, CPU, GPU, radio and sensor demand estimates. One shared baseline applies throughout a segment.
10. **How do overlaps work?** The engine splits time at every task or charge boundary and evaluates only activities present in each segment.
11. **How does the model avoid double-counting?** Display uses the largest requirement. Other components apply a bounded partial contribution from additional activities.
12. **How are charging breaks handled?** A user enters start, duration and assumed input power. Work continues during the break and stored energy saturates at estimated full capacity.
13. **Can charging erase a failed task?** First depletion and unmet Wh survive later recharge, so the mission still reports an interruption.
14. **How does learning work?** An elapsed-time weighted update fits a global demand multiplier to the ratio of measured and modeled discharge power.
15. **What stops calibration drift?** Bounds, maximum sample gap, power outlier checks and charge-state exclusions reject unsuitable learning intervals.
16. **Why use a rule-based parser?** Common activities and explicit durations can be recognized locally and deterministically. The user reviews the resulting schedule.
17. **How does readiness differ from probability?** The 0–100 index measures conservative energy coverage against the reserve. No probabilistic success rate has been validated.
18. **How are forecast ranges computed?** Conservative demand multipliers produce low and high charge trajectories. Historical percentage-point error broadens the envelope when available.
19. **How is prediction error evaluated?** Accepted, comparable observations near the 15-minute target produce signed errors. The mean absolute error is expressed in percentage points.
20. **Why are benchmark scenarios comparable?** Both use the same initial state, mission, duration, calibration and opportunity to charge. Display assumptions vary with the proposed strategy.
21. **What protects essential tasks?** Optimization preserves schedule entries and applies a display floor for critical visual work. Essential tasks exclude automatic timeout reduction.
22. **What does the app actually change?** Explicitly allowed actions include its sampling interval and eligible Android brightness or timeout settings. Android battery saver opens as a manual system shortcut.
23. **What happens when Android denies permission?** Restricted writes stop and the UI offers the official settings screen. Other features continue.
24. **How are writes verified?** The app records old and proposed values, executes the official write, then reads the value back before recording success.
25. **How does restore handle a manual change?** It compares the current value with the saved target and preserves a different value selected by the user.
26. **How does Kotlin communicate with Flutter?** This version is native Kotlin throughout, per the implementation request. Compose calls the ViewModel directly. No cross-runtime bridge is needed.
27. **What is persisted?** SQLite holds timestamped observations, forecast matches, completed outcomes and action logs. Preferences persist the structured plan, active timing, calibration and consent.
28. **How does the app handle process death?** It reloads the mission, elapsed duration and resume timestamp, then reads current telemetry. Gaps invalidate pending accuracy comparisons.
29. **How are routines inferred?** Observed charger connections at the same local hour on at least three distinct dates support a charging-window suggestion. Sparse observations stay in a learning state.
30. **How is information kept private?** The app has no internet permission or remote identity. Export writes a CSV to the destination selected by the user.
31. **How is monitoring overhead bounded?** Foreground sampling sleeps between reads, persists summarized history, and cancels the sampling job on pause. Longer sampling can be selected as an optimization.
32. **How would you validate real energy savings?** Repeat controlled matched workloads on physical hardware. Keep radios, brightness policy, screen time and starting thermal state comparable and report noise and uncertainty.
33. **What are the main scaling limits?** Storage is bounded by retention and queries use timestamps. Device heterogeneity and unknown workloads limit calibration quality more than backend capacity.
34. **What does automated testing establish?** JVM tests cover unit conversion and model invariants. Instrumented tests exercise the UI on an Android runtime. Physical discharge accuracy requires separate hardware evidence.
35. **What would improve the next version?** Collect opt-in, controlled physical-device traces, estimate task-specific parameters only with sufficient coverage and evaluate uncertainty against held-out observations.
