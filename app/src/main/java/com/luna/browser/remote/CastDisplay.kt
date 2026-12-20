package com.luna.browser.remote

import android.app.Activity
import android.app.Dialog
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.local.cast.Link
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

/** A Back press or leaving the TV app immediately ends the media session. */
class CastDisplay(private val activity: Activity) {
    private var link by mutableStateOf<Link?>(null)
    private var panel: Dialog? = null
    private var renderer: SurfaceViewRenderer? = null
    private var waiting: ((String?) -> Unit)? = null
    val active get() = link != null

    fun start(offer: String, reply: (String?) -> Unit) {
        if (active || activity.isDestroyed) return reply(null)
        waiting = reply
        runCatching {
            val session = Link(activity, ::stop)
            link = session
            val video = SurfaceViewRenderer(activity)
            renderer = video
            video.init(session.egl.eglBaseContext, null)
            video.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)
            session.sink = video
            val dialog = Dialog(activity, android.R.style.Theme_Material_NoActionBar_Fullscreen)
            panel = dialog
            dialog.setContentView(video)
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SECURE)
            dialog.setOnDismissListener { if (link === session) stop() }
            dialog.show()
            session.receive(offer) { sdp ->
                waiting?.invoke(sdp)
                waiting = null
            }
        }.onFailure { stop() }
    }

    fun stop() {
        waiting?.invoke(null)
        waiting = null
        val old = link
        link = null
        panel?.dismiss()
        panel = null
        renderer?.release()
        renderer = null
        old?.close()
    }
}
