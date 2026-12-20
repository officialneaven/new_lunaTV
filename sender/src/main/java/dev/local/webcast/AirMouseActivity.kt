package dev.local.webcast

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.net.Uri
import android.widget.Toast
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource as str
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.luna.browser.ui.theme.*
import com.luna.browser.ui.components.Aurora
import kotlinx.coroutines.*
import javax.net.ssl.SSLHandshakeException

/** Non-exported. No WebView, deep links, Cast credentials, or intent-controlled targets. */
class AirMouseActivity : ComponentActivity() {
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private lateinit var control: AirControl
    private var resumed by mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        control = AirControl.shared(this)
        setContent {
            LunaTheme("night", false) {
                if (resumed) AirScreen(control, ::finish, ::toggleBubble, ::connect)
            }
        }
    }
    override fun onResume() {
        super.onResume()
        resumed = true
        control.visible = true
        control.syncBubble()
        if (!control.busy && control.active == null) control.scan()
    }
    override fun onPause() {
        resumed = false
        control.active?.discard()
        control.endScan()
        super.onPause()
    }
    override fun onStop() {
        control.visible = false
        control.syncBubble()
        super.onStop()
    }
    private fun connect(code: String) {
        if (!control.pairing && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        control.start(code)
    }
    private fun toggleBubble() {
        control.changeFloating(!control.floating || !Settings.canDrawOverlays(this))
        if (control.floating && !Settings.canDrawOverlays(this)) {
            runCatching { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))) }
                .onFailure { Toast.makeText(this,R.string.air_overlay_help,Toast.LENGTH_LONG).show() }
        } else if (control.floating) {
            Toast.makeText(this,R.string.air_float_hint,Toast.LENGTH_SHORT).show()
        }
    }
}

internal class AirControl(private val context: Context) {
    companion object {
        private var current: AirControl? = null
        // The Activity, receiver and foreground service live in the same private process.
        fun shared(context: Context) = current ?: AirControl(context.applicationContext).also { current = it }
    }
    private val saved = context.getSharedPreferences("airmouse", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: Job? = null
    private var scan: TvDiscovery? = null
    private var client: TvMouse? = null
    private var pairingJob: Deferred<Unit>? = null
    private var peer = saved.getString("ip", null)
    var visible = false
    var service: AirService? = null
    var floating by mutableStateOf(saved.getBoolean("floating",false))
        private set
    fun changeFloating(value: Boolean) {
        floating = value
        saved.edit { putBoolean("floating",value) }
        syncBubble()
    }
    fun syncBubble() { service?.syncBubble() }
    fun tools(): TvTools? {
        if (active == null) return null
        val buffer = active
        return TvTools(TvEndpoint.parse(address) ?: return null, saved.getString("pin",null) ?: return null) {
            active === buffer
        }
    }
    var pairing by mutableStateOf(peer == null)
        private set
    var address by mutableStateOf("")
    var available by mutableStateOf(emptyList<TvEndpoint>())
    var connections by mutableStateOf(emptyList<TvEndpoint>())
    var busy by mutableStateOf(false)
    var notice by mutableIntStateOf(0)
    var active by mutableStateOf<MotionBuffer?>(null)
    var hasPair by mutableStateOf(peer != null)
    val choices get() = if (pairing) available else connections

    fun scan() {
        if (!visible || busy || active != null) return
        scan?.close()
        available = emptyList()
        connections = emptyList()
        scan = TvDiscovery(context) { pair, list ->
            if (pair) available = list else connections = list
            if (!busy && address.isBlank() && pair == pairing) prefill()
        }
    }

    private fun prefill() {
        val first = if (pairing) choices.singleOrNull() else choices.singleOrNull { it.ip == peer }
        address = first?.toString().orEmpty()
    }

    fun mode(pair: Boolean) {
        if (busy) return
        pairing = pair
        notice = 0
        prefill()
    }

    fun forget() {
        stop()
        saved.edit { remove("ip"); remove("pin") }
        peer = null
        hasPair = false
        mode(true)
        notice = R.string.air_revoke
    }

    fun start(code: String) {
        val tv = TvEndpoint.parse(address) ?: return
        if (busy || active != null) return
        if (pairing && pairingJob?.isActive == true) { notice = R.string.air_wait; return }
        if (!pairing && (peer == null || (tv.ip != peer && !saved.contains("pin")))) {
            notice = R.string.air_repair
            return
        }
        busy = true
        notice = 0
        val wasPair = pairing
        if (!wasPair) {
            try {
                context.startForegroundService(Intent(context,AirService::class.java))
            } catch (_: RuntimeException) {
                busy = false
                notice = R.string.air_error
                return
            }
        }
        session = scope.launch {
            try {
                if (wasPair) {
                    val task = scope.async(Dispatchers.IO) { TvIdentity.pair(tv,code) }
                    pairingJob = task
                    withTimeout(20_000) { task.await() }
                    saved.edit { putString("ip", tv.ip); remove("pin") }
                    hasPair = true
                    peer = tv.ip
                    pairing = false
                    prefill()
                    notice = R.string.air_paired
                } else {
                    maintain(tv)
                }
            } catch (_: TimeoutCancellationException) {
                notice = R.string.air_pair_error
            } catch (e: CancellationException) {
                throw e
            } catch (_: SSLHandshakeException) {
                if (isActive) notice = if (wasPair) R.string.air_pair_error else R.string.air_repair
            } catch (_: Exception) {
                if (isActive) notice = if (wasPair) R.string.air_pair_error else R.string.air_error
            } catch (_: LinkageError) {
                if (isActive) notice = R.string.air_pair_error
            } finally {
                if (isActive) {
                    busy = false
                    client?.close()
                    client = null
                    active = null
                    if (!wasPair) closeService()
                    if (scan == null) scan()
                }
            }
        }
    }
    fun stop() {
        session?.cancel()
        session = null
        val old = client
        client = null
        if (old != null) scope.launch(Dispatchers.IO + NonCancellable) { old.close() }
        active = null
        busy = false
        closeService()
    }
    private fun closeService() {
        syncBubble()
        context.stopService(Intent(context,AirService::class.java))
    }
    fun endScan() {
        scan?.close()
        scan = null
    }

    private suspend fun retryAddress(old: TvEndpoint): TvEndpoint {
        val next = CompletableDeferred<TvEndpoint>()
        val discovery = TvDiscovery(context) { pairing, list ->
            if (!pairing) list.singleOrNull { it.ip == old.ip }?.let { next.complete(it) }
        }
        return try { withTimeoutOrNull(3200) { next.await() } ?: old }
        finally { discovery.close() }
    }

    private suspend fun maintain(initial: TvEndpoint) {
        var tv = initial
        var ready = false
        var attempts = 0
        while (currentCoroutineContext().isActive) {
            val mouse = TvMouse()
            client = mouse
            val pin = saved.getString("pin",null)
            try {
                withContext(Dispatchers.IO) {
                    mouse.run(tv,pin) { fingerprint ->
                        saved.edit { putString("ip",tv.ip); putString("pin",fingerprint) }
                        peer = tv.ip
                        address = tv.toString()
                        busy = false
                        ready = true
                        attempts = 0
                        notice = 0
                        endScan()
                        active = mouse.motion
                        syncBubble()
                    }
                }
                return
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (!ready || e is SSLHandshakeException || attempts >= 5) throw e
                active?.discard()
                active = null
                busy = true
                notice = R.string.air_retrying
                syncBubble()
                delay(longArrayOf(1000,3000,8000,20000,45000)[attempts++])
                tv = retryAddress(tv)
            }
        }
    }
}

@Composable
private fun AirScreen(control: AirControl, exit: () -> Unit, toggle: () -> Unit, connect: (String) -> Unit) {
    val pad = control.active
    var tasks by remember(pad) { mutableStateOf(false) }
    fun back() {
        if (tasks) tasks = false else exit()
    }
    BackHandler { back() }
    Box(Modifier.fillMaxSize().background(Bg)) {
        Aurora(animated = false, dim = .28f)
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Header(str(if (tasks) R.string.air_tasks else R.string.air_title),::back) {
                if (pad == null && !control.busy)
                    Action(Icons.Rounded.Refresh,R.string.refresh) {
                        control.address = ""
                        control.scan()
                    }
                if (pad != null && !tasks) {
                    val enabled = control.floating && Settings.canDrawOverlays(androidx.compose.ui.platform.LocalContext.current)
                    Action(Icons.Rounded.Apps,R.string.air_tasks) { tasks = true }
                    Action(Icons.Rounded.PictureInPictureAlt, if (enabled) R.string.air_float_off else R.string.air_float,
                        if (enabled) Success else TextSecondary, toggle)
                }
                if (pad != null || control.busy) Action(Icons.Rounded.LinkOff,R.string.air_disconnect,Danger) {
                    control.stop()
                    control.scan()
                }
            }
            if (pad == null) AirSetup(control,connect)
            else if (tasks) TaskPanel(control)
            else {
                Text(str(R.string.air_background),style = T.caption,modifier = Modifier.padding(horizontal = 18.dp))
                AirPad(pad,control.address)
            }
        }
    }
}
