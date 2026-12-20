package dev.local.webcast

import kotlinx.coroutines.*
import java.net.Socket

/** No command text is accepted from an activity, network peer, or web page. */
internal class TvOperation private constructor(val command: String) {
    companion object {
        val cast = TvOperation("content query --uri content://com.luna.browser.debug.aircast/ticket --user 0")
        private const val USER = "test \"$(am get-current-user)\" = 0"
        val inspect = TvOperation(
            "$USER && echo APPS && pm list packages -3 -e --user 0" +
            " && echo TV && cmd package query-activities --components --user 0 -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER" +
            " && cmd package query-activities --components --user 0 -a android.intent.action.MAIN -c android.intent.category.LAUNCHER" +
            " && echo PROTECTED && cmd package query-activities --components --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME" +
            " && cmd package query-services --components --user 0 -a android.view.InputMethod" +
            " && cmd package query-services --components --user 0 -a android.accessibilityservice.AccessibilityService" +
            " && cmd package query-services --components --user 0 -a android.net.VpnService" +
            " && echo RUNNING && ps -A -o USER,RSS,NAME && echo END"
        )
        fun stop(task: TvTask): TvOperation {
            val name = task.pkg
            require(TvTasks.allowed(name,task.installed))
            val type = if (task.installed) "-3" else "-s"
            return TvOperation("$USER && pm list packages $type -e --user 0 | grep -Fxq 'package:$name'" +
                " && am force-stop --user 0 $name && echo STOPPED")
        }
    }
}

internal data class TvTask(val pkg: String, val installed: Boolean, val rssKb: Long) {
    val label get() = TvTasks.names[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
}

internal object TvTasks {
    private val optional = mapOf(
        "com.netflix.ninja" to "Netflix", "com.google.android.youtube.tv" to "YouTube",
        "com.google.android.youtube.tvmusic" to "YouTube Music", "com.google.android.play.games" to "Google Play Games",
        "com.amazon.amazonvideo.livingroom" to "Prime Video", "com.google.android.videos" to "Google TV Movies",
        "com.tcl.channelplus" to "TCL Channel", "com.tcl.esticker" to "TCL Showmode",
        "com.tcl.smartalexa" to "Alexa", "com.tcl.waterfall.overseas" to "BrowseHere"
    )
    val names = optional + mapOf(
        "org.smarttube.beta" to "SmartTube", "me.daophim.tv" to "Đảo Phim TV", "me.daophim.app" to "Đảo Phim",
        "cm.aptoide.pt" to "Aptoide", "com.soundcloud.android" to "SoundCloud",
        "net.fptplay.ottbox" to "FPT Play", "com.alphainventor.filemanager" to "File Manager +",
        "org.localsend.localsend_app" to "LocalSend", "vn.vtv.vtvgotv" to "VTVgo"
    )
    private val pkgPattern = Regex("""[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+""")
    private val process = Regex("""u0_a\d+\s+(\d+)\s+([A-Za-z0-9_.]+)(?::\S+)?""")
    fun allowed(pkg: String, installed: Boolean): Boolean {
        if (pkg.length !in 3..180 || !pkgPattern.matches(pkg)) return false
        if (pkg in optional) return true
        return installed && listOf("android.","com.android.","com.google.android.","com.luna.",
            "dev.local.","com.tcl.","com.mediatek.","com.netflix.").none { pkg.startsWith(it) }
    }
    fun parse(text: String): List<TvTask> {
        val installed = mutableSetOf<String>()
        val launch = mutableSetOf<String>()
        val protect = mutableSetOf<String>()
        val rss = mutableMapOf<String,Long>()
        val markers = listOf("APPS","TV","PROTECTED","RUNNING","END")
        var part = -1
        for (row in text.lineSequence().map { it.trim() }) {
            if (row == markers.getOrNull(part+1)) { part++; continue }
            check(row !in markers && !row.contains("Exception") && !row.startsWith("Error:"))
            when (part) {
                0 -> if (row.startsWith("package:")) installed += row.removePrefix("package:")
                1 -> if ('/' in row) launch += row.substringBefore('/')
                2 -> if ('/' in row) protect += row.substringBefore('/')
                3 -> {
                    val match = process.matchEntire(row) ?: continue
                    val name = match.groupValues[2]
                    val size = match.groupValues[1].toLongOrNull() ?: continue
                    rss[name] = (rss[name] ?: 0L) + size
                }
            }
        }
        check(part == 4 && protect.isNotEmpty() && launch.isNotEmpty() && rss.isNotEmpty())
        return rss.mapNotNull { (pkg,size) ->
            if (pkg in protect || pkg !in launch && pkg !in optional || !allowed(pkg,pkg in installed)) null
            else TvTask(pkg, pkg in installed,size)
        }.sortedByDescending { it.rssKb }
    }
}

/** A separate short-lived TLS connection pinned to the currently connected TV. */
internal class TvTools(private val tv: TvEndpoint, private val pin: String, private val valid: () -> Boolean) {
    private suspend fun request(op: TvOperation): String {
        check(valid())
        val result = withContext(Dispatchers.IO) {
            Socket().tvSession(tv,pin) { wire, _ ->
                currentCoroutineContext().ensureActive()
                check(valid())
                wire.query(op)
            }
        }
        check(valid())
        return result
    }
    suspend fun tasks() = TvTasks.parse(request(TvOperation.inspect))
    suspend fun stop(task: TvTask): List<TvTask> {
        // One TLS handshake per confirmation. Never replay a stop after a transport error.
        check(valid())
        return withContext(Dispatchers.IO) {
            Socket().tvSession(tv,pin) { wire, _ ->
                suspend fun run(op: TvOperation): String {
                    currentCoroutineContext().ensureActive()
                    check(valid())
                    return wire.query(op)
                }
                val before = TvTasks.parse(run(TvOperation.inspect))
                val fresh = before.firstOrNull { it.pkg == task.pkg && it.installed == task.installed }
                    ?: return@tvSession before
                check(run(TvOperation.stop(fresh)) == "STOPPED")
                delay(650)
                TvTasks.parse(run(TvOperation.inspect))
            }
        }.also { check(valid()) }
    }
    suspend fun ticket(): String {
        val response = request(TvOperation.cast)
        val match = Regex("""Row: 0 grant=(87(?:6[5-9]|7[0-5]))/([a-zA-Z0-9_-]{43})""").matchEntire(response)
            ?: error("Open Luna on the TV")
        return "http://${tv.ip}:${match.groupValues[1]}/#pair=${match.groupValues[2]}"
    }
}
