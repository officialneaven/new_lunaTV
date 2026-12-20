package dev.local.webcast

import android.app.*
import android.content.*
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.*
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import kotlin.math.*

/** Keeps the user-started connection alive without a wake lock or background sensor polling. */
class AirService : Service() {
    private val control by lazy { AirControl.shared(this) }
    private var bubble: MouseBubble? = null
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_SCREEN_OFF) hide() else syncBubble()
        }
    }
    override fun onBind(i: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        control.service = this
        registerReceiver(screen,IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        })
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = "tv_mouse"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(id,getString(R.string.air_title),NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this,22,Intent(this,AirMouseActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        startForeground(83,Notification.Builder(this,id).setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(getString(R.string.air_title)).setContentText(getString(R.string.air_resume))
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).build())
        if (control.active == null && !control.busy) stopSelf(startId)
        syncBubble()
        return START_NOT_STICKY
    }
    private fun hide() { bubble?.close(); bubble = null }
    internal fun syncBubble() {
        val pad = control.active
        if (pad == null || control.visible || !control.floating || !Settings.canDrawOverlays(this) ||
            !getSystemService(PowerManager::class.java).isInteractive ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            hide()
        } else if (bubble == null) {
            bubble = MouseBubble(this,pad).also { it.show() }
        }
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        hide()
        syncBubble()
    }
    override fun onDestroy() {
        hide()
        unregisterReceiver(screen)
        if (control.service === this) control.service = null
        super.onDestroy()
    }
}

/** Small non-focusable window. Only its own bounds consume touch. */
internal class MouseBubble(private val c: Context, private val pad: MotionBuffer) : SensorEventListener {
    private val wm = c.getSystemService(WindowManager::class.java)
    private val sm = c.getSystemService(SensorManager::class.java)
    private val density = c.resources.displayMetrics.density
    private fun dp(v: Int) = (density*v).roundToInt()
    private val main = Handler(Looper.getMainLooper())
    private val wrist = WristMotion()
    private val speed = c.getSharedPreferences("airmouse",0).getFloat("gain",1f)
    private var open = false
    private var air = false
    private var freezeUntil = 0L
    private val params = WindowManager.LayoutParams(dp(52),dp(52),
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SECURE,
        PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = c.resources.displayMetrics.widthPixels - dp(64)
            y = dp(160)
        }
    private val box = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        elevation = dp(6).toFloat()
        background = shape(0xff201e36.toInt(),26)
        setPadding(dp(3),dp(3),dp(3),dp(3))
    }
    private fun shape(value: Int, radius: Int) = GradientDrawable().apply {
        setColor(value)
        cornerRadius = dp(radius).toFloat()
    }
    private fun label(title: String) = TextView(c).apply {
        text = title
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        textSize = 14f
        background = shape(0xff403767.toInt(),19)
        maxLines = 2
    }
    private val grip = label("↕")
    private val mode = label("Air")
    private val area = label("")
    private fun stopWrist() {
        sm.unregisterListener(this)
        air = false
        wrist.reset()
        mode.setTextColor(Color.WHITE)
        area.text = c.getString(R.string.air_swipe)
    }
    private fun click() {
        freezeUntil = System.nanoTime() + 140_000_000L
        wrist.reset()
        pad.click()
    }
    private fun restartTimer() {
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ if (open) draw(false) },30_000)
    }
    override fun onAccuracyChanged(s: Sensor, accuracy: Int) {}
    override fun onSensorChanged(e: SensorEvent) {
        if (!air) return
        val v=e.values
        if (e.sensor.type != Sensor.TYPE_GYROSCOPE) wrist.gravity(v[0],v[1],v[2])
        else if (System.nanoTime() >= freezeUntil) {
            wrist.step(v[0],v[1],v[2],e.timestamp,box.display?.rotation ?: 0,760f*speed,pad)
            if (abs(v[0])+abs(v[1])+abs(v[2]) > .18f) restartTimer()
        }
    }
    private fun toggle() {
        restartTimer()
        if (air) { stopWrist(); return }
        val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) ?: return
        air = sm.registerListener(this,gyro,16_667)
        if (air) {
            (sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER))
                ?.let { sm.registerListener(this,it,33_333) }
            mode.setTextColor(0xff77f0c1.toInt())
            area.text = c.getString(R.string.air_wrist)
        }
    }
    private fun update() {
        val display = c.resources.displayMetrics
        params.x = params.x.coerceIn(0,max(0,display.widthPixels-params.width))
        params.y = params.y.coerceIn(0,max(0,display.heightPixels-params.height-dp(44)))
        runCatching { wm.updateViewLayout(box,params) }.onFailure { close() }
    }
    private fun draw(expand: Boolean) {
        main.removeCallbacksAndMessages(null)
        stopWrist()
        open = expand
        box.removeAllViews()
        (grip.parent as? ViewGroup)?.removeView(grip)
        (mode.parent as? ViewGroup)?.removeView(mode)
        params.width = dp(if (open) 242 else 52)
        params.height = dp(if (open) 262 else 52)
        grip.text = if (open) "↕" else "◉"
        grip.contentDescription = c.getString(R.string.air_title)
        if (!open) box.addView(grip,-1,-1) else {
            val row = LinearLayout(c)
            row.addView(grip,dp(50),dp(48))
            row.addView(mode,LinearLayout.LayoutParams(0,dp(48),1f))
            row.addView(label("−").apply {
                contentDescription = c.getString(R.string.air_minimize)
                setOnClickListener { draw(false) }
            },dp(50),dp(48))
            box.addView(row,-1,dp(48))
            box.addView(area,LinearLayout.LayoutParams(-1,0,1f).apply { setMargins(0,dp(4),0,dp(4)) })
            box.addView(label(c.getString(R.string.air_click)).apply {
                setOnClickListener { click(); restartTimer() }
            },-1,dp(48))
            restartTimer()
        }
        update()
    }
    @Suppress("ClickableViewAccessibility")
    fun show() {
        var x0=0f; var y0=0f; var px=0; var py=0; var dragged=false
        grip.setOnClickListener { draw(!open) }
        grip.setOnTouchListener { v,e ->
            if (open) restartTimer()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    x0=e.rawX; y0=e.rawY; px=params.x; py=params.y; dragged=false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(e.rawX-x0,e.rawY-y0) > dp(5)) dragged=true
                    if (dragged) {
                        params.x=px+(e.rawX-x0).roundToInt()
                        params.y=py+(e.rawY-y0).roundToInt()
                        update()
                    }
                }
                MotionEvent.ACTION_UP -> if (!dragged) v.performClick()
            }
            true
        }
        mode.setOnClickListener { toggle() }
        var lastX=0f; var lastY=0f; var travel=0f; var wheel=0f; var multi=false
        area.setOnClickListener { click() }
        area.setOnTouchListener { v,e ->
            restartTimer()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { travel=0f; multi=false; wheel=0f }
                MotionEvent.ACTION_POINTER_DOWN -> multi=true
                MotionEvent.ACTION_MOVE -> {
                    val x=e.x-lastX; val y=e.y-lastY
                    travel += hypot(x,y)
                    if (e.pointerCount > 1) {
                        wheel -= y/dp(24)
                        if (abs(wheel)>=1) { pad.move(0f,0f,wheel.toInt()); wheel-=wheel.toInt() }
                    } else if (!air && !multi && travel>dp(4)) pad.move(x*speed*2/density,y*speed*2/density)
                }
                MotionEvent.ACTION_UP -> if (!multi && travel<=dp(4) && e.eventTime-e.downTime<450) v.performClick()
            }
            lastX=e.x; lastY=e.y
            true
        }
        runCatching { wm.addView(box,params); draw(false) }.onFailure { close() }
    }
    fun close() {
        main.removeCallbacksAndMessages(null)
        stopWrist()
        pad.discard()
        runCatching { wm.removeViewImmediate(box) }
    }
}
