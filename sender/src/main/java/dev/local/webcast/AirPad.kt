package dev.local.webcast

import android.hardware.*
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource as str
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luna.browser.ui.theme.*
import kotlin.math.abs

@Composable
internal fun AirPad(buffer: MotionBuffer, target: String) {
    val context = LocalContext.current
    val view = LocalView.current
    val manager = remember { context.getSystemService(SensorManager::class.java) }
    val gyro = remember { manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) }
    var air by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("airmouse",0) }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("gain",1f)) }
    val currentSpeed by rememberUpdatedState(speed)
    val wrist = remember { WristMotion() }
    var freezeUntil by remember { mutableLongStateOf(0L) }
    fun click() {
        freezeUntil = System.nanoTime() + 140_000_000L
        wrist.reset()
        buffer.click()
    }

    // The user's normal screen timeout still applies. No wake lock.
    val rotation = LocalConfiguration.current.let { view.display?.rotation ?: 0 }
    DisposableEffect(air,rotation) {
        buffer.clearMotion()
        wrist.reset()
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
            override fun onSensorChanged(e: SensorEvent) {
                val v = e.values
                if (e.sensor.type == Sensor.TYPE_GYROSCOPE) {
                    if (System.nanoTime() >= freezeUntil)
                        wrist.step(v[0],v[1],v[2],e.timestamp,rotation,760*currentSpeed,buffer)
                } else wrist.gravity(v[0],v[1],v[2])
            }
        }
        if (air && gyro != null) {
            val gravity = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            gravity?.let { manager.registerListener(listener,it,33_333) }
            if (!manager.registerListener(listener,gyro,16_667)) air = false
        }
        val lifecycle = view.findViewTreeLifecycleOwner()?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                manager.unregisterListener(listener)
                wrist.reset()
                air = false
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer); manager.unregisterListener(listener); wrist.reset() }
    }
    val shape = RoundedCornerShape(28.dp)
    val color = Accent
    val label = str(R.string.air_click)
    val pad: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.clip(shape)
            .background(Brush.linearGradient(listOf(SurfaceHigh, AccentDeep.copy(alpha = .5f))))
            .border(1.dp,if (air) Accent else Outline,shape)
            .semantics { onClick(label) { click(); true } }
            .pointerInput(buffer,air) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var moved = false
                    var multi = false
                    var wheel = 0f
                    var lastTime = down.uptimeMillis
                    var travel = Offset.Zero
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        lastTime = event.changes.first().uptimeMillis
                        if (pressed.size >= 2) {
                            multi = true
                            wheel += event.calculatePan().y / (28*density)
                            if (abs(wheel) >= 1) {
                                val ticks = wheel.toInt()
                                buffer.move(0f,0f,-ticks)
                                wheel -= ticks
                            }
                        } else if (!multi && pressed.size == 1) {
                            val d = pressed.first().positionChange()
                            travel += d
                            val wasMoving = moved
                            moved = moved || travel.getDistance() > viewConfiguration.touchSlop
                            if (moved && !air) {
                                val move = (if (wasMoving) d else travel) * (1.7f*currentSpeed/density)
                                buffer.move(move.x,move.y)
                            }
                        }
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    if (!multi && !moved && lastTime-down.uptimeMillis < 450) click()
                }
            }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                for (i in 1..7) for (j in 1..7) {
                    if (j !in 3..5) drawCircle(color.copy(alpha = .24f),1.5.dp.toPx(),
                        Offset(size.width*i/8,size.height*j/8))
                }
            }
            Column(Modifier.padding(18.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (air) Icons.Rounded.ScreenRotation else Icons.Rounded.TouchApp,null,
                    modifier = Modifier.size(42.dp),tint = Accent)
                Spacer(Modifier.height(10.dp))
                Text(str(if (air) R.string.air_wrist else R.string.air_swipe),style = T.label,textAlign = TextAlign.Center)
            }
        }
    }
    val controls: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tv,null,tint = Success)
                Spacer(Modifier.width(10.dp))
                Text(target,style = T.caption,modifier = Modifier.weight(1f))
                Text(str(R.string.air_title),style = T.label)
                Spacer(Modifier.width(8.dp))
                Switch(air, { air = it },enabled = gyro != null)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(str(R.string.air_speed),style = T.caption)
                Slider(speed,{ speed = it },Modifier.weight(1f).padding(horizontal = 12.dp),
                    valueRange = .35f..2.4f, onValueChangeFinished = { prefs.edit { putFloat("gain",speed) } })
                Text("${(speed*100).toInt()}%",style = T.caption)
            }
            Button(::click,Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Icon(Icons.Rounded.Mouse,null)
                Spacer(Modifier.width(10.dp))
                Text(label)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(18.dp,4.dp,18.dp,18.dp)) {
        if (maxWidth >= 580.dp && maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(),horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                pad(Modifier.weight(1f).fillMaxHeight())
                controls(Modifier.weight(1f).align(Alignment.CenterVertically).verticalScroll(rememberScrollState()))
            }
        } else {
            Column(Modifier.fillMaxSize(),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                pad(Modifier.weight(1f).fillMaxWidth())
                controls(Modifier.fillMaxWidth())
            }
        }
    }
}
