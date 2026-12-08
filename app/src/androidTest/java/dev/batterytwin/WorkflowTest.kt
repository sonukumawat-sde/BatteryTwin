package dev.batterytwin

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkflowTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val ctx=instrumentation.targetContext
    private val device=UiDevice.getInstance(instrumentation)
    private fun visible(text:String)=device.wait(Until.findObject(By.text(text)),600)
    private fun find(text:String):UiObject2 {
        visible(text)?.let { return it }
        val x=device.displayWidth*9/10
        val height=device.displayHeight
        for (forward in listOf(true,false)) {
            val from=if(forward) height*4/5 else height/4
            val to=if(forward) height/4 else height*4/5
            repeat(14) {
                device.swipe(x,from,x,to,30)
                visible(text)?.let { return it }
            }
        }
        val dump=java.io.ByteArrayOutputStream()
        device.dumpWindowHierarchy(dump)
        val texts=Regex("""text="([^"]+)"""").findAll(dump.toString()).map { it.groupValues[1] }.toList()
        error("Missing UI control: $text. Visible: $texts")
    }
    private fun tap(text:String){
        val node=find(text)
        val target=generateSequence(node) { it.parent }.firstOrNull { it.isClickable } ?: node
        target.click()
        device.waitForIdle()
    }
    private fun samplingState(expected:Int) {
        val prefs=ctx.getSharedPreferences("twin",0)
        val deadline=android.os.SystemClock.uptimeMillis()+6000
        while(prefs.getInt("interval",10)!=expected && android.os.SystemClock.uptimeMillis()<deadline)
            android.os.SystemClock.sleep(100)
        assertEquals("Stored sampling interval",expected,prefs.getInt("interval",10))
    }
    private fun launch(){
        ctx.startActivity(Intent(ctx,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        device.wait(Until.hasObject(By.pkg(ctx.packageName).depth(0)),12000)
    }
    @Test fun planSimulateTrackRestoreAndReopen(){
        launch()
        if(visible("Start monitoring")!=null)tap("Start monitoring")
        find("Energy Command Center");tap("Twin");find("Battery Digital Twin");tap("Mission")
        device.findObject(By.clazz("android.widget.EditText")).text="Navigation for 45 minutes then music for 20 minutes"
        device.pressBackIfKeyboardVisible()
        tap("Parse activities");find("Navigation");tap("Open what-if simulator")
        find("What-if simulator")
        val slider=device.wait(Until.findObject(By.desc("Brightness")),1500)
        if(slider!=null)slider.click() else { find("Brightness");device.findObject(By.desc("Brightness"))?.click() }
        device.pressBack();tap("Start mission");tap("Pause mission")
        launch();tap("Mission");tap("Resume mission");tap("Finish mission")
        device.findObject(By.desc("Settings")).click()
        val prefs=ctx.getSharedPreferences("twin",0)
        if(!prefs.getBoolean("allowSampling",false)) { find("Allow longer sampling intervals");device.findObject(By.desc("Allow longer sampling intervals")).click() }
        tap("Optimize")
        find("Use 30-second sampling")
        device.swipe(device.displayWidth*9/10,device.displayHeight*4/5,device.displayWidth*9/10,device.displayHeight/2,35)
        tap("Use 30-second sampling");samplingState(30)
        tap("Restore previous settings");samplingState(10)
        tap("Open benchmark lab");tap("Export benchmark CSV")
        val picker=By.pkg(java.util.regex.Pattern.compile(".*documentsui.*")).depth(0)
        var opened=device.wait(Until.hasObject(picker),15000)
        if (!opened && device.hasObject(By.textContains("Files isn't responding"))) {
            device.findObject(By.text("Wait"))?.click()
            opened=device.wait(Until.hasObject(picker),15000)
        }
        assertTrue("Android document picker",opened)
        val save=device.wait(Until.findObject(By.text(java.util.regex.Pattern.compile("(?i)^save$"))),12000)
        assertNotNull("Picker save action",save)
        save.click()
        assertNotNull("Export confirmation",device.wait(Until.findObject(By.text("CSV report saved")),12000))
        tap("Insights");find("COMPLETED MISSIONS")
    }
    private fun UiDevice.pressBackIfKeyboardVisible(){
        if(executeShellCommand("dumpsys input_method").contains("mInputShown=true")) pressBack()
    }
}
