# Energy model

## Supply and demand

The energy counter supplies remaining Wh when its value and inferred full capacity are plausible. Otherwise, remaining mAh times terminal voltage gives a Wh estimate. The named fallback is user capacity or a disclosed generic 4000 mAh prior, multiplied by an assumed 3.8 V. The model needs an actual Android battery percentage in all cases. Counter-derived capacity fitting requires at least 5% charge. This linear approximation is sensitive to voltage, load, age and gauge rounding.

Discharge power is voltage times the magnitude of negative current in amperes on an unplugged, discharging device. Each of twelve activity profiles contains display, CPU, GPU, radio and sensor watt priors. Baseline demand is 0.35 W per segment. Display demand uses the largest active display requirement. Other components use peak plus 30% of residual concurrent demand, capped at 1.45 times peak. Task intensity scales the non-display component demand. Context scales the display, compute, network and sensor components. These initial constants are engineering assumptions.

The engine sorts task and charging boundaries. For each segment, it integrates watts times hours. Assumed charge input offsets demand during the break. The implementation clips displayed energy to pack bounds and records unmet demand and first depletion. A later charging break cannot erase an earlier interruption.

## Learning and uncertainty

The engine compares observed discharge watts with modeled task watts. Outside an active workload it uses an interactive reading or idle prior. Exponential smoothing uses an elapsed-time weight of 1 − exp(−seconds/180). Ratios are bounded to 0.4–2.5. Valid consecutive discharge readings must be 3–95 seconds apart and 0.08–18 W. The resulting device-wide factor and count persist locally. A user switching apps without an accurate plan can bias the fit.

The demand envelope is ±40% below 20 calibration intervals and ±25% thereafter. Matched historical MAE broadens the charge envelope. Neither range has a validated statistical coverage level. The forecast consumes no random numbers.

## Readiness and comparison

The conservative margin is the lowest modeled energy along the adverse trajectory, less reserve energy, historical error allowance and unmet demand. Readiness is 100 × (1 + marginWh / (conservative demandWh + reserveWh)), rounded and clipped to 0–100 with a small denominator floor. A nominal depletion makes the mission unlikely to complete. A negative conservative margin flags a reserve risk. Readiness is an index.

The optimized forecast varies the brightness target on the same cell, calibration, workload and charge schedule. Saved Wh is baseline demand minus optimized demand. Runtime equivalent divides that difference by smoothed discharge watts when available. An unchanged scenario reports zero projected improvement.

Every 15 minutes of eligible monitoring, BatteryTwin can record a stationary-context forecast. It matches the predicted end charge to a nearby later reading. A power interruption, observation gap or context change invalidates pending comparisons. MAE is the mean absolute percentage-point error over matched forecasts.
