package dev.local.webcast

import kotlin.math.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal data class TvEndpoint(val ip: String, val port: Int) {
    override fun toString() = "$ip:$port"
    companion object {
        fun parse(raw: String): TvEndpoint? {
            val parts = raw.trim().split(':')
            if (parts.size != 2) return null
            val octets = parts[0].split('.').map { item ->
                item.toIntOrNull()?.takeIf { it in 0..255 && it.toString() == item } ?: return null
            }
            if (octets.size != 4 || octets[3] == 255) return null
            val (a,b) = octets
            if (!(a == 10 || a == 172 && b in 16..31 || a == 192 && b == 168)) return null
            val port = parts[1].toIntOrNull() ?: return null
            if (port !in 1024..65535 || port == 5555 || port.toString() != parts[1]) return null
            return TvEndpoint(parts[0], port)
        }
    }
}

internal object MouseInput {
    // Three buttons, relative X, Y and wheel. Same descriptor as the physical TCL test.
    private val descriptor = "05 01 09 02 A1 01 09 01 A1 00 05 09 19 01 29 03 15 00 25 01 95 03 75 01 81 02 95 01 75 05 81 03 05 01 09 30 09 31 09 38 15 81 25 7F 75 08 95 03 81 06 C0 C0"
        .split(' ').joinToString(",") { it.toInt(16).toString() }
    val register = """{"id":1,"command":"register","name":"Luna AirMouse","vid":4617,"pid":17697,"bus":"usb","descriptor":[$descriptor]}""" + "\n"
    fun report(x: Int = 0, y: Int = 0, wheel: Int = 0, down: Boolean = false): String {
        fun encode(v: Int) = v.coerceIn(-127,127) and 255
        return """{"id":1,"command":"report","report":[${if (down) 1 else 0},${encode(x)},${encode(y)},${encode(wheel)}]}""" + "\n"
    }
    // Keep both button transitions in one ADB write.
    val click = report(down = true) + """{"id":1,"command":"delay","duration":65}""" + "\n" + report()
}

internal class MotionBuffer {
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val ready = ArrayDeque<String>()
    private var dx = 0f
    private var dy = 0f
    private var scroll = 0
    private var movedAt = 0L

    @Synchronized fun move(x: Float, y: Float, wheel: Int = 0, time: Long = System.nanoTime()) {
        if (!x.isFinite() || !y.isFinite()) return
        if (time - movedAt > 180_000_000) clearMotion()
        movedAt = time
        dx = (dx + x).coerceIn(-127f,127f)
        dy = (dy + y).coerceIn(-127f,127f)
        scroll = (scroll + wheel).coerceIn(-6,6)
        if (abs(dx) >= 1 || abs(dy) >= 1 || scroll != 0) wake.trySend(Unit)
    }
    @Synchronized fun click() {
        if (ready.size >= 4) return
        val preceding = takeMotion(System.nanoTime()).orEmpty()
        clearMotion()
        ready.addLast(preceding + MouseInput.click)
        wake.trySend(Unit)
    }
    suspend fun awaitReport(timeoutMs: Long): String? = withTimeoutOrNull(timeoutMs) {
        var batch = next()
        while (batch == null) {
            wake.receive()
            batch = next()
        }
        batch
    }
    @Synchronized fun discard() { clearMotion(); ready.clear() }
    @Synchronized fun next(time: Long = System.nanoTime()) = ready.removeFirstOrNull() ?: takeMotion(time)
    @Synchronized fun clearMotion() { dx = 0f; dy = 0f; scroll = 0 }
    private fun takeMotion(time: Long): String? {
        if (time - movedAt > 180_000_000) clearMotion()
        val x = dx.toInt()
        val y = dy.toInt()
        if (x == 0 && y == 0 && scroll == 0) return null
        dx -= x
        dy -= y
        return MouseInput.report(x, y, scroll).also { scroll = 0 }
    }
}

/** Project angular velocity onto gravity and the horizontal right-hand axis. */
internal class WristMotion {
    private var last = 0L
    private var vx = 0f
    private var vy = 0f
    private var gx = 0f
    private var gy = 0f
    private var gz = 1f
    fun gravity(x: Float, y: Float, z: Float) {
        val norm = sqrt(x*x + y*y + z*z)
        if (norm in 5f..15f) { gx = x/norm; gy = y/norm; gz = z/norm }
    }
    fun reset() { last = 0; vx = 0f; vy = 0f }
    fun step(x: Float, y: Float, z: Float, now: Long, rotation: Int, gain: Float, output: MotionBuffer) {
        val elapsed = (now-last) / 1_000_000_000f
        val first = last == 0L
        last = now
        if (first || elapsed !in .001f.. .08f) { vx = 0f; vy = 0f; return }
        val yaw = x*gx + y*gy + z*gz
        val right = when (rotation) { 1 -> -y; 2 -> -x; 3 -> y; else -> x }
        val tilt = when (rotation) { 1 -> -gy; 2 -> -gx; 3 -> gy; else -> gx }
        val pitch = (right - tilt*yaw) / sqrt(max(.08f, 1-tilt*tilt))
        fun smooth(old: Float, raw: Float): Float {
            val v = sign(raw) * max(0f, abs(raw) - .018f)
            val weight = (elapsed * (28 + 90*abs(v))).coerceIn(.08f, .94f)
            return old + (v-old)*weight
        }
        vx = smooth(vx,-yaw)
        vy = smooth(vy,-pitch)
        output.move(vx*elapsed*gain,vy*elapsed*gain)
    }
}
