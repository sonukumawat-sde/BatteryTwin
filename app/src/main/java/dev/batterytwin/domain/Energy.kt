package dev.batterytwin.domain

import kotlin.math.*

object Units {
    fun current(raw: Int?) = raw?.takeIf { it != Int.MIN_VALUE && abs(it.toLong()) <= 30_000_000 }?.div(1000.0)
    fun voltage(raw: Int?) = raw?.takeIf { it in 1000..10000 }?.div(1000.0)
    fun temperature(raw: Int?) = raw?.takeIf { it in -400..1000 }?.div(10.0)
    fun charge(raw: Int?) = raw?.takeIf { it in 1..100_000_000 }?.div(1000.0)
    fun energy(raw: Long?) = raw?.takeIf { it in 1L..1_000_000_000_000L }?.div(1e9)
    fun discharge(volts: Double?, milliAmps: Double?, unplugged: Boolean): Double? =
        if (unplugged && volts != null && milliAmps != null && milliAmps < 0) volts * -milliAmps / 1000 else null
}

data class Sample(
    val at: Long, val level: Double?, val plugged: Boolean?, val state: String, val source: String,
    val volts: Double?, val temp: Double?, val current: Double?, val avgCurrent: Double?,
    val charge: Double?, val energy: Double?, val health: String, val saver: Boolean?,
    val thermal: String, val interactive: Boolean?, val brightness: Int?, val network: String,
    val signal: String
) {
    val watts get() = Units.discharge(volts, current, plugged == false && state == "Discharging")
}

data class Cell(val fullWh: Double, val remainingWh: Double, val origin: String)
fun cell(sample: Sample, capacityMah: Int?): Cell? {
    val fraction = sample.level?.takeIf { it in 0.0..100.0 }?.div(100) ?: return null
    val measured = listOf(
        sample.energy to "Android energy counter",
        sample.charge?.let { q -> sample.volts?.let { q * it / 1000 } } to "Charge counter × terminal voltage"
    )
    if (fraction >= .05) for ((energy, origin) in measured) {
        if (energy != null && energy / fraction in 1.0..200.0) return Cell(energy / fraction, energy, origin)
    }
    val full = (capacityMah ?: 4000) * 3.8 / 1000
    val origin = if (capacityMah == null) "Generic 4,000 mAh assumption at 3.8 V" else "User capacity at assumed 3.8 V"
    return Cell(full, full * fraction, origin)
}

// Component watts are engineering priors. The baseline is shared across concurrent tasks.
enum class ActivityKind(val title: String, val display: Double, val cpu: Double, val gpu: Double,
                        val radio: Double, val sensors: Double) {
    Idle("Idle", .10,.04,.01,.05,.01), Browsing("Browsing", .95,.45,.12,.40,.02),
    Social("Social media", .95,.55,.20,.55,.04), Streaming("Video streaming",1.05,.5,.42,.65,.02),
    Audio("Audio playback",.04,.22,.02,.19,.01), Navigation("Navigation",1.10,.62,.30,.40,.45),
    Camera("Photography",1.10,.8,.50,.08,.65), Recording("Video recording",1.1,1.15,.72,.12,.85),
    Gaming("Gaming",1.2,1.35,1.55,.38,.18), Call("Video call",1.05,.92,.53,.94,.45),
    Reading("Reading",.85,.16,.06,.06,.01), Custom("Custom activity",.75,.48,.23,.25,.10)
}
enum class Priority { Essential, Important, Flexible }
data class Task(val kind: ActivityKind, val start: Int, val minutes: Int, val priority: Priority = Priority.Important,
                val intensity: Double = 1.0) {
    init { require(start in 0..1439 && minutes in 1..1440 - start && intensity in .25..2.0) }
    val end get() = start + minutes
}
data class Break(val start: Int, val minutes: Int, val watts: Double) {
    init { require(start in 0..1439 && minutes in 1..1440 - start && watts in .1..100.0) }
}
data class Plan(val title: String, val tasks: List<Task>, val reserve: Int = 15, val until: Int = 0, val topUp: Break? = null) {
    init { require(title.isNotBlank() && title.length <= 100 && tasks.size <= 64 && reserve in 0..90 && until in 0..1440) }
    val horizon get() = maxOf(tasks.maxOfOrNull { it.end } ?: 0, until, topUp?.let { it.start + it.minutes } ?: 0)
    fun remaining(elapsed: Int): Plan {
        val t = elapsed.coerceAtLeast(0)
        return copy(tasks = tasks.filter { it.end > t }.map { it.copy(start = max(0,it.start-t), minutes = it.end-max(t,it.start)) },
            until = max(0,until-t), topUp = topUp?.takeIf { it.start+it.minutes>t }?.let {
                it.copy(start=max(0,it.start-t), minutes=it.start+it.minutes-max(t,it.start)) })
    }
}
data class Context(val brightness: Double=.5, val compute: Double=1.0, val network: Double=1.0, val sensors: Double=1.0)
data class Calibration(val factor: Double=1.0, val count: Int=0, val smoothW: Double?=null) {
    fun observe(previous: Sample?, now: Sample, estimatedW: Double): Calibration {
        val power = now.watts ?: return this
        if (previous?.watts == null || now.at - previous.at !in 3_000..95_000 || power !in .08..18.0 || estimatedW < .1) return this
        val ratio = (power / estimatedW).coerceIn(.4, 2.5)
        val weight = 1 - exp(-(now.at-previous.at)/180_000.0)
        return Calibration((factor*(1-weight)+ratio*weight).coerceIn(.4,2.5), count+1,
            smoothW?.let { it*(1-weight)+power*weight } ?: power)
    }
}
fun contextFor(s: Sample) = Context((s.brightness ?: 128)/255.0, network=when(s.network) {
    "Cellular" -> 1.3; "Offline" -> .35; else -> 1.0
})
fun components(tasks: List<Task>, c: Context): List<Double> {
    val work = tasks.ifEmpty { listOf(Task(ActivityKind.Idle,0,1)) }
    fun shared(selector: (ActivityKind)->Double): Double {
        val loads = work.map { selector(it.kind)*it.intensity }
        val peak = loads.max()
        return min(peak*1.45, peak+.30*(loads.sum()-peak))
    }
    return listOf(.35, work.maxOf { it.kind.display }*(.20+1.60*c.brightness),
        shared { it.cpu }*c.compute, shared { it.gpu }*c.compute, shared { it.radio }*c.network, shared { it.sensors }*c.sensors)
}
data class Point(val minute: Int,val level: Double)
data class Forecast(val points: List<Point>, val requiredWh: Double, val end: Double, val low: Double, val high: Double,
                    val score: Int, val risk: String, val depletion: Int?, val deficitWh: Double, val margin: Double)
object Engine {
    fun predict(cell: Cell, plan: Plan, context: Context, calibration: Calibration, mae: Double?=null): Forecast {
        val points = mutableListOf(Point(0,100*cell.remainingWh/cell.fullWh))
        var nominal = cell.remainingWh
        var worst = nominal
        var best = nominal
        var required = 0.0
        var missing = 0.0
        var minimum = nominal
        var depletion: Int? = null
        val uncertainty = if (calibration.count < 20) .40 else .25
        val errorWh = (mae ?: 0.0)*cell.fullWh/100
        val boundaries = (listOf(0,plan.horizon) + plan.tasks.flatMap { listOf(it.start,it.end) } +
            listOfNotNull(plan.topUp?.start,plan.topUp?.let { it.start+it.minutes })).distinct().sorted()
        for ((start,end) in boundaries.zipWithNext()) {
            val hours=(end-start)/60.0
            val watts = components(plan.tasks.filter { it.start<=start && it.end>start },context).sum()*calibration.factor
            val input = plan.topUp?.takeIf { start in it.start until it.start+it.minutes }?.watts ?: 0.0
            required += watts*hours
            if (depletion==null && nominal <= (watts-input)*hours && watts>input)
                depletion=start+ceil(nominal.coerceAtLeast(0.0)*60/(watts-input)).toInt()
            nominal += (input-watts)*hours
            missing += max(0.0,-nominal)
            nominal=nominal.coerceIn(0.0,cell.fullWh)
            worst=(worst+(input-watts*(1+uncertainty))*hours).coerceIn(0.0,cell.fullWh)
            best=(best+(input-watts*(1-uncertainty))*hours).coerceIn(0.0,cell.fullWh)
            minimum=min(minimum,worst)
            points+=Point(end,100*nominal/cell.fullWh)
        }
        val reserveWh=plan.reserve*cell.fullWh/100
        val margin=(minimum-errorWh-reserveWh-missing)/cell.fullWh*100
        val score=(100*(1+(minimum-errorWh-reserveWh-missing)/max(.01,required*(1+uncertainty)+reserveWh))).roundToInt().coerceIn(0,100)
        val risk=when { depletion!=null -> "Unlikely to complete"; margin<0 -> "Reserve at risk"; else -> "Mission feasible" }
        return Forecast(points,required,points.last().level,max(0.0,(worst-errorWh)*100/cell.fullWh),
            min(100.0,(best+errorWh)*100/cell.fullWh),score,risk,depletion,missing,margin)
    }
}
enum class Mode(val reduction: Double) { Balanced(.15), MissionPriority(.08), Endurance(.30), Custom(.20) }
data class Strategy(val target: Int, val forecast: Forecast, val saved: Double, val utility: Double)
fun candidates(cell: Cell, plan: Plan, context: Context, cal: Calibration, floor: Int, mode: Mode, mae: Double?): List<Strategy> {
    val base=Engine.predict(cell,plan,context,cal,mae)
    val current=(context.brightness*255).roundToInt()
    val guard=if (plan.tasks.any { it.priority==Priority.Essential && it.kind in listOf(ActivityKind.Navigation,ActivityKind.Camera,ActivityKind.Recording) }) max(floor,100) else floor
    return listOf(.5,1.0).map { (current-255*mode.reduction*it).roundToInt().coerceAtLeast(guard) }.distinct().filter { it in 1 until current }.map { target ->
        val forecast=Engine.predict(cell,plan,context.copy(brightness=target/255.0),cal,mae)
        val saved=base.requiredWh-forecast.requiredWh
        Strategy(target,forecast,saved,saved/(1+(current-target)/255.0))
    }.filter { it.saved>.001 }.sortedByDescending { it.utility }
}
fun meanAbsoluteError(errors: List<Double>) = errors.takeIf { it.isNotEmpty() }?.map { abs(it) }?.average()
