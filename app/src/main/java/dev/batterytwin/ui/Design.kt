package dev.batterytwin.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*

val Ink=Color(0xFF0B100E)
val Panel=Color(0xFF151F1A)
val Line=Color(0xFF314438)
val Mint=Color(0xFF69E7A9)
val White=Color(0xFFF0FFF6)
val Muted=Color(0xFFA1B4A8)
val Amber=Color(0xFFFFB454)
val Coral=Color(0xFFFF7777)
val theme=darkColorScheme(primary=Mint,onPrimary=Ink,background=Ink,onBackground=White,surface=Panel,onSurface=White,
    surfaceVariant=Color(0xFF203128),onSurfaceVariant=Muted,outline=Line,secondary=Color(0xFF94CEFF),error=Coral)

@Composable fun Heading(text:String){ Text(text,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold,letterSpacing=(-.8).sp) }
@Composable fun Label(text:String){ Text(text.uppercase(),color=Mint,fontSize=11.sp,letterSpacing=1.4.sp,fontWeight=FontWeight.Bold) }
@Composable fun Note(text:String){ Text(text,color=Muted,style=MaterialTheme.typography.bodyMedium) }
@Composable fun CardBox(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(18.dp)).border(1.dp,Line,RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
}
@Composable fun Metric(name:String,value:String) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(name,Modifier.weight(1f),color=Muted);Text(value,Modifier.weight(1f),fontWeight=FontWeight.Medium)
    }
}
@Composable fun Action(name:String,enabled:Boolean=true,onClick:()->Unit){ Button(onClick,Modifier.fillMaxWidth(),enabled=enabled){Text(name)} }
@Composable fun Secondary(name:String,enabled:Boolean=true,onClick:()->Unit){ OutlinedButton(onClick,Modifier.fillMaxWidth(),enabled=enabled){Text(name)} }
@Composable fun Toggle(name:String,value:Boolean,change:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){ Text(name,Modifier.weight(1f));Switch(value,change,modifier=Modifier.semantics { contentDescription=name }) }
}
@Composable fun <T> Select(name:String,value:T,items:List<T>,label:(T)->String={it.toString()},change:(T)->Unit){
    var open by remember { mutableStateOf(false) }
    Box { OutlinedButton({open=true}){Text("$name · ${label(value)}  ▾")}
        DropdownMenu(open,{open=false}){ items.forEach { DropdownMenuItem(text={Text(label(it))},onClick={change(it);open=false}) } } }
}
@Composable fun Dial(name:String,value:Float,range:ClosedFloatingPointRange<Float>,display:String,change:(Float)->Unit){
    Metric(name,display);Slider(value.coerceIn(range),change,valueRange=range,modifier=Modifier.semantics { contentDescription=name })
}
@Composable fun ChargeBar(percent:Double?) {
    val value by animateFloatAsState((percent?.div(100)?.toFloat() ?: 0f).coerceIn(0f,1f),label="Charge")
    Canvas(Modifier.fillMaxWidth().height(42.dp).semantics { contentDescription="Battery charge ${percent?.roundToInt() ?: "unavailable"} percent" }) {
        val w=size.width-8.dp.toPx();val h=size.height;val r=CornerRadius(7.dp.toPx())
        drawRoundRect(Line,Offset.Zero,Size(w,h),r,style=Stroke(1.5.dp.toPx()))
        drawRoundRect(Line,Offset(w+2.dp.toPx(),h*.30f),Size(5.dp.toPx(),h*.40f),CornerRadius(2.dp.toPx()))
        val padding=5.dp.toPx();val gap=3.dp.toPx();val segment=(w-padding*2-gap*19)/20
        repeat(20){i->
            val pos=Offset(padding+i*(segment+gap),padding);val dim=Size(segment,h-padding*2)
            drawRoundRect(Line,pos,dim,CornerRadius(2.dp.toPx()))
            val filled=(value*20-i).coerceIn(0f,1f)
            if(filled>0) drawRoundRect(if(value<.15f) Amber else Mint,pos,dim.copy(width=segment*filled),CornerRadius(2.dp.toPx()))
        }
    }
}
data class Trace(val points:List<Pair<Double,Double>>,val color:Color)
@Composable fun Chart(lines:List<Trace>,caption:String,minY:Double=0.0,maxY:Double=100.0,maxGap:Double=Double.MAX_VALUE){
    Note(caption)
    val all=lines.flatMap { it.points }
    if(all.isEmpty()){Note("Waiting for observations.");return}
    Canvas(Modifier.fillMaxWidth().height(100.dp).semantics { contentDescription=caption }) {
        val x0=all.minOf { it.first };val x1=all.maxOf { it.first }
        fun pos(p:Pair<Double,Double>)=Offset((6+(size.width-12)*((p.first-x0)/max(1.0,x1-x0))).toFloat(),(6+(size.height-12)*(1-(p.second-minY)/max(.01,maxY-minY))).toFloat())
        repeat(3){val y=6+(size.height-12)*it/2;drawLine(Line,Offset(0f,y),Offset(size.width,y),1.dp.toPx())}
        lines.forEach { trace ->
            trace.points.zipWithNext().forEach { (a,b)-> if(b.first-a.first<=maxGap) drawLine(trace.color,pos(a),pos(b),2.dp.toPx()) }
            val stride=max(1,trace.points.size/70)
            trace.points.filterIndexed { i,_->i%stride==0 || i==trace.points.lastIndex }.forEach { drawCircle(trace.color,2.2.dp.toPx(),pos(it)) }
        }
    }
}
