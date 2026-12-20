package dev.local.webcast

import android.content.*
import android.os.*
import kotlinx.coroutines.*

/** Private IPC. Only a request for the TV of an active mouse session, no URL or command input. */
class AirCastReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val reply = intent.getParcelableExtra<ResultReceiver>("reply") ?: return
        val tools = AirControl.shared(context).tools()
        if (tools == null) { reply.send(0,null); return }
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val ticket = withTimeoutOrNull(8000) { tools.ticket() }
                reply.send(1,Bundle().apply { putString("ticket", ticket) })
            } catch (_: Exception) { reply.send(1,null) }
            finally { pending.finish() }
        }
    }
}

internal suspend fun Context.castFromAir(): String? {
    val value = CompletableDeferred<String?>()
    val receiver = object : ResultReceiver(Handler(Looper.getMainLooper())) {
        override fun onReceiveResult(resultCode: Int, data: Bundle?) {
            value.complete(data?.getString("ticket"))
        }
    }
    sendBroadcast(Intent(this,AirCastReceiver::class.java).putExtra("reply",receiver))
    return withTimeoutOrNull(9000) { value.await() }
}
