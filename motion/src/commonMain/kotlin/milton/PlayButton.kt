package milton

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.*

/** Two strokes on a 24 by 24 grid that become play, pause or an open ring. [t] runs from -1 (top) to 1. */
private fun stroke(right:Boolean,t:Float,pause:Float,ring:Float):Offset {
    val play=if(right){if(t<0)Offset(6+14*(1+t),4+8*(1+t)) else Offset(20-14*t,12+8*t)} else Offset(6f,12+8*t)
    val bar=Offset(if(right)17f else 7f,12+7*t)
    val still=lerp(play,bar,pause)
    if(ring==0f)return still
    // The bars bend into two arcs first. Then the lower ends meet and leave one opening.
    val bend=(ring/.65f).coerceAtMost(1f)
    val join=((ring-.65f)/.35f).coerceIn(0f,1f)*15
    val angle=(if(right)75*t+join else 180-75*t-join)*PI.toFloat()/180
    return lerp(still,Offset(12+7.5f*cos(angle),12+7.5f*sin(angle)),bend)
}

/** Play and pause. While sound is being prepared the pause bars curl into a turning ring, then part again. */
@Composable internal fun PlayButton(playing:Boolean,loading:Boolean,fn:()->Unit){
    val p=colors.current
    val motion=moving.current
    val busy=playing&&loading
    val pause=remember{Animatable(if(playing)1f else 0f)}
    val ring=remember{Animatable(0f)}
    val turn=remember{Animatable(0f)}
    val glow=remember{Animatable(1f)}
    LaunchedEffect(playing,motion){
        val to=if(playing)1f else 0f
        if(motion)pause.animateTo(to,tween(240,easing=FastOutSlowInEasing)) else pause.snapTo(to)
    }
    LaunchedEffect(busy,motion){
        if(!motion){
            turn.snapTo(0f)
            if(busy){
                delay(200)
                ring.snapTo(1f)
                while(true){glow.animateTo(.45f,tween(700));glow.animateTo(1f,tween(700))}
            }
            ring.snapTo(0f);glow.snapTo(1f)
        } else if(busy){
            glow.snapTo(1f)
            // Saved speech starts at once, so a short wait never shows a ring.
            if(ring.value==0f)delay(200)
            launch{ring.animateTo(1f,tween(460,easing=FastOutSlowInEasing))}
            turn.animateTo(turn.value+180,tween(620,easing=FastOutLinearInEasing))
            while(true){turn.snapTo(turn.value%360);turn.animateTo(turn.value+360,tween(950,easing=LinearEasing))}
        } else if(ring.value>0){
            // Half turns look the same once the ring has parted, so it always settles upright.
            val end=(floor((turn.value+70)/180)+1)*180
            launch{ring.animateTo(0f,tween(480,easing=FastOutSlowInEasing))}
            turn.animateTo(end,tween(480,easing=LinearOutSlowInEasing))
            turn.snapTo(0f)
        }
    }
    val a=remember{Path()}
    val b=remember{Path()}
    Box(Modifier.background(p.accent,CircleShape).size(48.dp).press(if(playing)"Pause" else "Play",.88f,action=fn)
        .semantics{if(busy)stateDescription="Preparing"}.drawBehind{
            val unit=24.dp.toPx()/24
            val left=(size.width-24*unit)/2
            val top=(size.height-24*unit)/2
            fun trace(path:Path,right:Boolean){
                path.rewind()
                for(i in 0..24){
                    val o=stroke(right,i/12f-1,pause.value,ring.value)
                    if(i==0)path.moveTo(left+o.x*unit,top+o.y*unit) else path.lineTo(left+o.x*unit,top+o.y*unit)
                }
            }
            trace(a,false);trace(b,true)
            rotate(turn.value){
                val line=Stroke(1.85f*unit,cap=StrokeCap.Round,join=StrokeJoin.Round)
                drawPath(a,p.bg,glow.value,line)
                drawPath(b,p.bg,glow.value,line)
            }
        })
}
