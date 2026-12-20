package dev.local.webcast

import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.webkit.WebView

internal class SwipeWeb(activity: android.app.Activity, val cast: MobileCast) : WebView(activity) {
    fun position() = (10000.0 * scrollY / maxOf(1,computeVerticalScrollRange()-height)).toInt().coerceIn(0,10000)
    private var swipe: Swipe? = null
    private var consumed = false
    override fun onTouchEvent(event: MotionEvent): Boolean {
        fun point(i: Int) = Swipe.Point(event.getX(i)/resources.displayMetrics.density,event.getY(i)/resources.displayMetrics.density)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) { swipe = null; consumed = false; cast.touch(this); requestFocus() }
        if (consumed) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> swipe = if (event.pointerCount == 2)
                Swipe(point(0),point(1),event.eventTime) else null
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP -> swipe = null
            MotionEvent.ACTION_MOVE -> if (event.pointerCount == 2 && swipe?.moved(point(0),point(1),event.eventTime) == true) {
                consumed = true
                val cancel = MotionEvent.obtain(event)
                cancel.action = MotionEvent.ACTION_CANCEL
                super.onTouchEvent(cancel)
                cancel.recycle()
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                cast.gesture(this, swipe?.down == true)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
