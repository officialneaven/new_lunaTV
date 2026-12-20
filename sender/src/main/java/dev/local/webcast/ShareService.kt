package dev.local.webcast

import android.app.*
import android.content.Intent
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import dev.local.cast.Link
import org.webrtc.*
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream
import kotlin.math.roundToInt

class ShareService : Service() {
    companion object {
        private val active = androidx.compose.runtime.mutableStateOf(false)
        val sharing get() = active.value
    }
    private var link: Link? = null
    private var capture: ScreenCapturerAndroid? = null
    private var helper: SurfaceTextureHelper? = null
    private var source: VideoSource? = null
    private var track: VideoTrack? = null
    private val main = Handler(Looper.getMainLooper())
    private val quality = CastQuality()
    private var size = 0 to 0

    private fun adapt(w: Int, h: Int) {
        size = w to h
        val scale = minOf(1f, quality.longEdge.toFloat() / maxOf(w,h,1))
        fun even(n: Int) = ((n * scale / 2).roundToInt() * 2).coerceAtLeast(2)
        source?.adaptOutputFormat(even(w),even(h),quality.fps)
    }

    private fun monitor(session: Link) {
        main.postDelayed({
            if (link !== session) return@postDelayed
            session.senderPressure { reason ->
                if (link === session) {
                    if (quality.observe(reason)) adapt(size.first,size.second)
                    monitor(session)
                }
            }
        },5000)
    }
    override fun onBind(intent: Intent?) = null

    private fun dimensions(w: Int, h: Int): Pair<Int, Int> {
        val scale = minOf(1f, 1440f / maxOf(w, h, 1))
        fun size(n: Int) = ((n * scale / 2).roundToInt() * 2).coerceAtLeast(2)
        return size(w) to size(h)
    }
    override fun onStartCommand(intent: Intent, flags: Int, startId: Int): Int {
        if (intent.action == "stop") { stopSelf(); return START_NOT_STICKY }
        if (link != null) return START_NOT_STICKY
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("cast", "Web Cast", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0, Intent(this, javaClass).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(this, "cast").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(getString(R.string.sharing)).setContentText(intent.getStringExtra("host"))
            .setOngoing(true).addAction(Notification.Action.Builder(null, getString(R.string.stop), stop).build()).build()
        startForeground(82, note)
        active.value = true
        runCatching {
            val target = Target(intent.getStringExtra("host")!!, intent.getStringExtra("pin")!!)
            @Suppress("DEPRECATION")
            val permission = intent.getParcelableExtra<Intent>("projection")!!
            val session = Link(this) { stopSelf() }
            link = session
            val src = session.factory.createVideoSource(true)
            source = src
            val texture = SurfaceTextureHelper.create("WebCast", session.egl.eglBaseContext)
            helper = texture
            val capturer = ScreenCapturerAndroid(permission, object : MediaProjection.Callback() {
                override fun onStop() { main.post { if (link === session) stopSelf() } }
                override fun onCapturedContentResize(width: Int, height: Int) {
                    val (w,h) = dimensions(width,height)
                    main.post { if (link === session) {
                        capture?.changeCaptureFormat(w,h,30)
                        adapt(w,h)
                    } }
                }
            })
            capture = capturer
            capturer.initialize(texture, applicationContext, src.capturerObserver)
            val dm = resources.displayMetrics
            val (w,h) = dimensions(dm.widthPixels, dm.heightPixels)
            capturer.startCapture(w,h,30)
            adapt(w,h)
            monitor(session)
            val video = session.factory.createVideoTrack("page", src)
            track = video
            session.send(video) { offer ->
                Thread {
                    val answer = runCatching {
                        val out = ByteArrayOutputStream()
                        GZIPOutputStream(out).use { it.write(offer.toByteArray()) }
                        val body = Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
                        target.post("cast", body).getString("answer")
                    }.getOrNull()
                    main.post {
                        if (link === session) {
                            if (answer != null) session.accept(answer) else fail()
                        }
                    }
                }.start()
            }
        }.onFailure { fail() }
        return START_NOT_STICKY
    }

    private fun fail() {
        Toast.makeText(this, R.string.failed, Toast.LENGTH_LONG).show()
        stopSelf()
    }
    override fun onDestroy() {
        active.value = false
        val old = link
        link = null
        main.removeCallbacksAndMessages(null)
        runCatching { capture?.stopCapture() }
        capture?.dispose()
        track?.dispose()
        source?.dispose()
        helper?.dispose()
        old?.close()
        super.onDestroy()
    }
}
