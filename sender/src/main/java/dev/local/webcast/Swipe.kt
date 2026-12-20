package dev.local.webcast

import kotlin.math.abs
import kotlin.math.hypot

/** Coordinates in dp, taken from stable pointer ids. Fail closed on pinch, rotation or a third finger. */
class Swipe(private val a: Point, private val b: Point, private val started: Long) {
    data class Point(val x: Float, val y: Float)
    private var cancelled = false
    var down = false
        private set
    fun moved(c: Point, d: Point, now: Long): Boolean {
        val up = minOf(a.y - c.y, b.y - d.y)
        val fall = minOf(c.y - a.y, d.y - b.y)
        val distanceY = maxOf(up, fall)
        val drift = maxOf(abs(a.x - c.x), abs(b.x - d.x))
        val distance = hypot(a.x-b.x, a.y-b.y)
        val delta = abs(distance - hypot(c.x-d.x, c.y-d.y))
        if (now-started > 850 || delta > maxOf(18f,distance*.18f) ||
            abs((a.y-c.y)-(b.y-d.y)) > 42 || drift > 48) cancelled = true
        if (cancelled || distanceY < 88 || drift > distanceY*.45f) return false
        down = fall > up
        cancelled = true
        return true
    }
}
