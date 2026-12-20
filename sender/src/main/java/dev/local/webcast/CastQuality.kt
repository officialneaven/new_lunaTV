package dev.local.webcast

/** Reduce work only after repeated signs of encoder or bandwidth pressure.
 * Require sustained recovery before moving up one rung. */
internal class CastQuality {
    private var level = 0
    private var loaded = 0
    private var stable = 0
    val longEdge get() = when (level) { 0 -> 1440; 1 -> 1200; else -> 960 }
    val fps get() = when (level) { 0 -> 30; 1 -> 24; else -> 18 }

    fun observe(reason: String?): Boolean {
        loaded = if (reason == "cpu" || reason == "bandwidth") loaded + 1 else 0
        stable = if (reason == "none") stable + 1 else 0
        val before = level
        if (loaded >= 2) { level = (level + 1).coerceAtMost(2); loaded = 0 }
        if (stable >= 6) { level = (level - 1).coerceAtLeast(0); stable = 0 }
        return before != level
    }
}
