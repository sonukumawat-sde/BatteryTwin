package dev.batterytwin.domain

import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    private val pack=Cell(15.0,8.0,"fixture")
    private val task=Task(ActivityKind.Navigation,0,60,Priority.Essential)
    private val plan=Plan("Test",listOf(task))
    private val context=Context()
    private val cal=Calibration()
    private val sample=Sample(10000,50.0,false,"Discharging","Unplugged",4.0,30.0,-500.0,null,2000.0,null,"Good",false,"None",true,128,"Wi-Fi","Unavailable")

    @Test fun unitsAndMissingSensors() {
        assertEquals(-500.0,Units.current(-500000)!!,0.0)
        assertEquals(3.8,Units.voltage(3800)!!,0.0)
        assertEquals(29.9,Units.temperature(299)!!,0.0)
        assertEquals(2.0,Units.energy(2_000_000_000L)!!,0.0)
        assertEquals(2345.0,Units.charge(2345000)!!,0.0)
        assertNull(Units.current(Int.MIN_VALUE)); assertNull(Units.energy(Long.MIN_VALUE))
        assertNull(Units.voltage(0)); assertEquals(0.0,Units.current(0)!!,0.0)
    }
    @Test fun netPowerDirection() {
        assertEquals(2.0,sample.watts!!,0.0)
        assertNull(sample.copy(plugged=true).watts); assertNull(sample.copy(current=500.0).watts)
    }
    @Test fun energySourcePriority() {
        assertEquals(8.0,cell(sample,null)!!.remainingWh,0.0)
        assertEquals(7.0,cell(sample.copy(energy=7.0),null)!!.remainingWh,0.0)
        assertEquals(19.0,cell(sample.copy(charge=null),5000)!!.fullWh,0.0)
        assertNull(cell(sample.copy(level=null),null))
    }
    @Test fun separateAndOverlappingTasks() {
        val one=Engine.predict(pack,plan,context,cal).requiredWh
        val sequential=plan.copy(tasks=listOf(task,task.copy(start=60)))
        val overlap=plan.copy(tasks=listOf(task,task))
        assertEquals(one*2,Engine.predict(pack,sequential,context,cal).requiredWh,1e-8)
        assertTrue(Engine.predict(pack,overlap,context,cal).requiredWh in one..one*1.5)
    }
    @Test fun monotoneAndBoundedWithDeficit() {
        val f=Engine.predict(pack,plan.copy(until=1440,tasks=listOf(task.copy(minutes=1440))),context,cal)
        assertTrue(f.points.zipWithNext().all { (a,b)->a.level>=b.level })
        assertEquals(0.0,f.end,0.0); assertTrue(f.deficitWh>0); assertNotNull(f.depletion)
    }
    @Test fun chargingBreakCannotOverfillOrErasePriorDepletion() {
        val f=Engine.predict(Cell(15.0,.1,"test"),plan.copy(topUp=Break(55,5,100.0)),context,cal)
        assertNotNull(f.depletion); assertTrue(f.end in 1.0..100.0); assertEquals("Unlikely to complete",f.risk)
    }
    @Test fun highReserveReducesReadiness() {
        val low=Engine.predict(pack,plan.copy(reserve=0),context,cal)
        val high=Engine.predict(pack,plan.copy(reserve=80),context,cal)
        assertTrue(high.score<low.score); assertTrue(high.score in 0..100)
    }
    @Test fun parserSupportsHoursAndConcurrency() {
        val tasks=Planner.parse("Gaming for two hours, followed by browsing for 30 minutes while music for 20 min.")
        assertEquals(listOf(0,120,120),tasks.map { it.start }); assertEquals(120,tasks.first().minutes)
    }
    @Test fun parserRejectsAmbiguityAndOverflow() {
        for (s in listOf("maps","unknown for 8 min","maps and music for 10 min","gaming for 30 hours","maps for 0 min","maps for -5 min"))
            assertTrue(runCatching { Planner.parse(s) }.isFailure)
    }
    @Test fun optimizationPreservesWorkAndFloor() {
        val options=candidates(pack,plan,context,cal,30,Mode.Endurance,null)
        assertTrue(options.isNotEmpty()); assertTrue(options.all { it.target>=100 })
        assertEquals(options.sortedByDescending { it.utility },options)
        assertTrue(candidates(pack,plan,context,cal,220,Mode.Balanced,null).isEmpty())
        assertEquals(task,plan.tasks.single())
    }
    @Test fun calibrationRejectsGapsAndCharging() {
        assertEquals(cal,cal.observe(null,sample,1.0))
        assertEquals(cal,cal.observe(sample,sample.copy(at=200000),1.0))
        assertEquals(cal,cal.observe(sample,sample.copy(at=20000,plugged=true),1.0))
        val next=cal.observe(sample,sample.copy(at=20000),.15)
        assertEquals(1,next.count); assertTrue(next.factor in 1.0..2.5)
    }
    @Test fun remainingTimelinePreservesOffsets() {
        val remaining=plan.copy(tasks=listOf(task,task.copy(start=70)),topUp=Break(30,10,4.0)).remaining(35)
        assertEquals(listOf(0,35),remaining.tasks.map { it.start })
        assertEquals(25,remaining.tasks.first().minutes); assertEquals(5,remaining.topUp!!.minutes)
    }
    @Test fun accuracyRequiresMatches() {
        assertNull(meanAbsoluteError(emptyList())); assertEquals(3.0,meanAbsoluteError(listOf(-2.0,4.0))!!,0.0)
    }
}
