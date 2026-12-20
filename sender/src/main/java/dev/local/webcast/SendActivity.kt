package dev.local.webcast

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.*
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.luna.browser.AppState
import com.luna.browser.Screen
import com.luna.browser.R as L
import com.luna.browser.browser.TabPolicy
import dev.local.cast.Session

internal enum class Panel { Menu, Cast, Site }

class SendActivity : ComponentActivity() {
    internal lateinit var app: AppState
    internal lateinit var cast: MobileCast
    internal var panel by mutableStateOf<Panel?>(null)
    private var projectionTarget: Target? = null

    private val scanner = registerForActivityResult(ScanContract()) { result ->
        result.contents?.let { cast.pairQr(it) }
    }
    private val voice = registerForActivityResult(StartActivityForResult()) {
        if (it.resultCode == RESULT_OK && !app.locked) {
            it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { text ->
                app.addressOpen = false
                if (app.store.resolve(text).substringBefore(':') in listOf("https", "http")) app.openUrl(text)
            }
        }
    }
    private val projection = registerForActivityResult(StartActivityForResult()) {
        val tv = projectionTarget ?: return@registerForActivityResult
        projectionTarget = null
        if (it.resultCode == RESULT_OK && it.data != null && tv === cast.target && !app.locked) {
            val service = Intent(this, ShareService::class.java).putExtra("projection", it.data)
            startForegroundService(tv.attach(service))
            panel = null
        }
    }

    internal fun scan() = scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
        .setOrientationLocked(false).setBeepEnabled(false).setPrompt(getString(R.string.scan)))

    internal fun openAirMouse() {
        if (!app.locked && app.screen != Screen.Profiles && !ShareService.sharing) {
            panel = null
            startActivity(Intent(this, AirMouseActivity::class.java))
        }
    }

    internal fun project() {
        if (Build.VERSION.SDK_INT < 34) { cast.notice = R.string.legacy; return }
        projectionTarget = cast.target ?: return
        projection.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
    }
    internal fun stopLive() { stopService(Intent(this, ShareService::class.java)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = AppState(this) { SwipeWeb(it, cast) }
        cast = MobileCast(this, app)
        app.onExit = { finish() }
        val speech = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
        app.voiceAvailable = speech.resolveActivity(packageManager) != null
        app.startVoice = { runCatching { voice.launch(speech) }.onFailure { app.toast(L.string.toast_no_voice) } }
        app.registerNetwork()
        app.launch()
        if (savedInstanceState == null) receive(intent)
        setContent { MobileBrowser(this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(source: Intent) {
        if (app.locked || app.screen == Screen.Profiles) return
        when (source.action) {
            Intent.ACTION_VIEW -> {
                val url = source.dataString ?: return
                if (Session.pages(url)?.singleOrNull() != url) return
                dismissOverlays()
                val i = app.tabs.importPages(listOf(url)) ?: return app.toast(L.string.toast_tab_limit, TabPolicy.MAX_TABS)
                app.openTab(i)
            }
            Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                val raw = if (source.action == Intent.ACTION_SEND) source.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    else source.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT)?.joinToString("\n")
                val links = Regex("""https?://\S+""").findAll(raw.orEmpty()).take(9).joinToString("\n") { it.value }
                dismissOverlays()
                cast.draft = links
                panel = Panel.Cast
            }
        }
    }

    private fun dismissOverlays() {
        panel = null
        app.addressOpen = false
        app.findOpen = false
        cast.unlink()
        if (app.screen == Screen.Browser && app.browser.customView != null) app.browser.exitFullscreen()
    }

    override fun onResume() {
        super.onResume()
        app.foreground = true
        if (app.screen == Screen.Browser) {
            app.browser.webView.onResume()
            app.tabs.partnerController()?.webView?.onResume()
        }
        cast.listen()
    }

    override fun onPause() {
        app.foreground = false
        cast.pause()
        if (app.screen == Screen.Browser) {
            app.browser.webView.onPause()
            app.tabs.partnerController()?.webView?.onPause()
        }
        super.onPause()
    }

    override fun onDestroy() {
        app.destroy()
        super.onDestroy()
    }
}
