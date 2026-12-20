package com.luna.browser.browser

import android.app.ActivityManager
import android.content.Context

data class TvMemory(val available: Long, val total: Long, val threshold: Long, val low: Boolean) {
    companion object {
        fun read(context: Context): TvMemory? = runCatching {
            val info = ActivityManager.MemoryInfo()
            context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
            require(info.totalMem > 0L && info.availMem in 0..info.totalMem)
            TvMemory(info.availMem, info.totalMem, info.threshold, info.lowMemory)
        }.getOrNull()
    }
}

/** Samples only on an action or lifecycle event. A short recovery period prevents
 * repeatedly allocating and evicting a third renderer at the memory boundary. */
class TvPerformance(private val entryLevel: Boolean) {
    private var roomySince: Long? = null

    fun budget(mode: String, memory: TvMemory?, now: Long, split: Boolean, video: Boolean): Int {
        val critical = memory?.let { it.low || it.available <= it.threshold } == true
        val roomy = memory != null && !critical && !entryLevel &&
            memory.available >= maxOf(memory.threshold * 2, memory.total / 3)
        if (!roomy) roomySince = null else if (roomySince == null) roomySince = now
        val limit = when {
            critical || mode == "eco" || mode == "cinema" || video -> 1
            entryLevel || memory == null -> 2
            mode == "speed" && memory.available > memory.threshold + memory.total / 12 -> 3
            roomy && now - (roomySince ?: now) >= 20_000 -> 3
            else -> 2
        }
        return if (split) limit.coerceAtLeast(2) else limit
    }

    companion object {
        fun pollMs(mode: String, controls: Boolean, buffering: Boolean): Long = when {
            controls || buffering -> 600L
            mode == "eco" -> 3000L
            mode == "speed" -> 1200L
            else -> 2000L
        }
    }
}
