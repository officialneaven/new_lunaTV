package dev.local.webcast

import androidx.compose.runtime.*
import androidx.core.content.edit
import com.luna.browser.AppState
import com.luna.browser.Screen
import com.luna.browser.browser.BrowserController
import dev.local.cast.Session
import kotlinx.coroutines.*

internal class MobileCast(
    private val phone: SendActivity,
    private val app: AppState,
    private val transmit: suspend (Target, String, String) -> org.json.JSONObject? = { tv, action, value ->
        withContext(Dispatchers.IO) { runCatching { tv.post(action, value) }.getOrNull() }
    },
) {
    var target by mutableStateOf(Target.current)
        private set
    var draft by mutableStateOf("")
    var incoming by mutableStateOf<Pair<String, Int>?>(null)
    var linked by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var notice by mutableStateOf<Int?>(null)
    private var polling: Job? = null
    private var following: Job? = null
    private var restoring: Job? = null
    private val prefs = phone.getSharedPreferences("tv", 0)
    val lastHost get() = prefs.getString("host", "").orEmpty()

    private suspend fun Target.request(action: String, value: String = "") = transmit(this, action, value)

    private fun report(id: Int) {
        if (phone.panel == Panel.Cast) notice = id else app.toast(id)
    }

    fun disconnect() {
        pause()
        target = null
        Target.current = null
        notice = null
        phone.stopLive()
    }

    fun pairAir() {
        if (busy || !app.foreground || app.locked || app.screen == Screen.Profiles) return
        app.scope.launch {
            busy = true
            notice = null
            val raw = try { phone.castFromAir() } finally { busy = false }
            if (!app.foreground || app.locked || phone.panel != Panel.Cast || target != null) return@launch
            if (raw == null) notice = R.string.air_cast_error else pairQr(raw)
        }
    }
    fun pairQr(raw: String) = pair(true) { Target.fromQr(raw).redeem() }
    fun pairPin(host: String, pin: String) = pair(false) {
        require(pin.matches(Regex("[0-9]{6}")))
        Target(host.trim().removePrefix("http://").trimEnd('/'), pin).also { it.post("ping") }
    }

    private fun pair(qr: Boolean, connect: () -> Target) {
        if (busy) return
        app.scope.launch {
            busy = true
            notice = null
            val tv = withContext(Dispatchers.IO) { runCatching(connect).getOrNull() }
            busy = false
            if (tv == null || tv.qrPaired != qr) return@launch report(if (qr) R.string.badqr else R.string.failed)
            target = tv
            Target.current = tv
            prefs.edit { putString("host", tv.host) }
            listen()
            if (draft.isBlank()) {
                phone.panel = null
                app.toast(if (qr) R.string.guide else R.string.linked)
            }
        }
    }

    fun touch(view: SwipeWeb) {
        restoring?.cancel()
        if (app.splitOn && app.tabs.partnerController()?.webView === view) app.switchPane()
    }

    fun gesture(view: SwipeWeb, down: Boolean) {
        if (app.screen != Screen.Browser || app.locked || !app.foreground || app.browser.webView !== view || app.addressOpen) return
        if (app.browser.isPrivate) return report(R.string.private_cast)
        if (down) pull() else present(listOf(app.browser))
    }

    fun panes(): List<BrowserController> = when {
        app.screen != Screen.Browser -> emptyList()
        app.splitOn -> listOfNotNull(app.tabs.splitLeft?.controller, app.tabs.splitRight?.controller)
        else -> listOf(app.browser)
    }

    fun present(group: List<BrowserController>) {
        if (group.isEmpty() || group.any { it.isPrivate }) return report(R.string.private_cast)
        if (group.any { it !in panes() }) return report(R.string.bad)
        val urls = group.map { it.webView.url.orEmpty() }
        if (urls.any { Session.pages(it)?.singleOrNull() != it } || urls.distinct().size != group.size)
            return report(if (group.size == 2) R.string.two else R.string.bad)
        send(urls, group.size == 2, group)
    }

    fun sendDraft(split: Boolean) {
        val urls = Session.pages(draft) ?: return report(R.string.bad)
        if (split && urls.size != 2) return report(R.string.two)
        send(urls, split, emptyList())
    }

    private fun send(urls: List<String>, split: Boolean, group: List<BrowserController>) {
        val tv = target ?: run { phone.panel = Panel.Cast; return }
        if (busy || app.locked || !app.foreground) return
        unlink()
        following = app.scope.launch {
            busy = true
            notice = null
            val ok = try {
                tv.request(if (split) "split" else "tabs", urls.joinToString("\n")) != null
            } finally { busy = false }
            if (!ok) return@launch report(R.string.failed)
            phone.panel = null
            draft = ""
            app.toast(R.string.sent)
            if (group.isEmpty()) return@launch
            // Only follow the exact pages the user chose. Keep at most one update in flight.
            val last = IntArray(group.size) { -1 }
            val failures = IntArray(group.size)
            linked = true
            try {
                delay(450)
                while (isActive && target === tv && app.foreground && !app.locked) {
                    var retry = false
                    for ((i, page) in group.withIndex()) {
                        if (page !in panes() || page.url != urls[i] || page.webView.url != urls[i]) return@launch
                        val position = (page.webView as SwipeWeb).position()
                        if (position == last[i]) continue
                        if (tv.request("position", "$position\n" + urls[i]) != null) {
                            last[i] = position
                            failures[i] = 0
                        } else {
                            if (++failures[i] >= 12) return@launch report(R.string.retry)
                            retry = true
                        }
                    }
                    delay(if (retry) 650 else 150)
                }
            } finally { linked = false }
        }
    }

    fun pull() {
        val tv = target?.takeIf { it.qrPaired } ?: run { phone.panel = Panel.Cast; return }
        unlink()
        phone.panel = null
        app.scope.launch {
            val ok = tv.request("pull") != null
            if (target === tv && app.foreground) report(if (ok) R.string.check_tv else R.string.failed)
        }
    }

    fun listen() {
        polling?.cancel()
        val tv = target?.takeIf { it.qrPaired } ?: return
        polling = app.scope.launch {
            var missed = 0
            while (isActive && app.foreground && target === tv) {
                if (!app.locked && app.screen != Screen.Profiles && incoming == null) {
                    val message = tv.request("inbox")?.optString("page")
                    if (message != null) {
                        missed = 0
                        if (!app.locked && app.screen != Screen.Profiles) {
                            Session.position(message)?.let { unlink(); incoming = it }
                        }
                    } else if (++missed >= 3) {
                        disconnect()
                        report(R.string.retry)
                        return@launch
                    }
                }
                delay(1800)
            }
        }
    }

    fun accept() {
        val (url, offset) = incoming ?: return
        incoming = null
        if (!app.foreground || app.locked || target?.qrPaired != true) return
        phone.panel = null
        app.addressOpen = false
        app.findOpen = false
        if (app.screen == Screen.Browser && app.browser.customView != null) app.browser.exitFullscreen()
        if (app.tabs.current.isPrivate && app.tabs.indexOfUrl(url) < 0) {
            app.newTab()
            if (app.tabs.current.isPrivate) return
        }
        app.resume(url)
        val page = app.browser
        val web = page.webView
        restoring?.cancel()
        restoring = app.scope.launch {
            fun here() = app.foreground && app.screen == Screen.Browser && app.browser === page && page.url == url
            withTimeoutOrNull(15_000) {
                while (here() && (web.url != url || web.progress < 100)) delay(120)
                for (wait in listOf(0L, 350L, 750L)) {
                    delay(wait)
                    if (!here() || web.url != url) break
                    web.evaluateJavascript("window.scrollTo(0,Math.max(0,document.documentElement.scrollHeight-innerHeight)*$offset/10000)", null)
                }
            }
        }
    }

    fun unlink() {
        following?.cancel()
        linked = false
    }

    fun pause() {
        polling?.cancel()
        incoming = null
        restoring?.cancel()
        unlink()
    }
}
