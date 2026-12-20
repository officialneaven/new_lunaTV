package dev.local.webcast

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import java.io.Closeable

/** Only the two authenticated Wireless debugging service types. Never connect from a callback. */
@Suppress("DEPRECATION")
internal class TvDiscovery(context: Context, private val notify: (Boolean, List<TvEndpoint>) -> Unit) : Closeable {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val pending = ArrayDeque<Pair<Boolean,NsdServiceInfo>>()
    private val endpoints = mutableMapOf<Pair<Boolean,String>,TvEndpoint>()
    private val names = mutableSetOf<Pair<Boolean,String>>()
    private var busy = false
    private var closed = false
    private fun publish(pair: Boolean) {
        if (!closed) notify(pair,endpoints.filterKeys { it.first == pair }.values.distinct())
    }
    private fun resolve() {
        if (busy || closed) return
        val (pair,info) = pending.removeFirstOrNull() ?: return
        val key = pair to info.serviceName
        busy = true
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = done(null)
            override fun onServiceResolved(s: NsdServiceInfo) =
                done(TvEndpoint.parse("${s.host?.hostAddress}:${s.port}"))
            fun done(tv: TvEndpoint?) {
                main.post {
                    if (!closed && key in names && tv != null) {
                        endpoints[key] = tv
                        publish(pair)
                    }
                    busy = false
                    resolve()
                }
            }
        }
        runCatching { nsd.resolveService(info,listener) }.onFailure { listener.done(null) }
    }

    private fun discover(pair: Boolean): NsdManager.DiscoveryListener {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(s: NsdServiceInfo) {
                main.post {
                    if (!closed && names.size < 24 && names.add(pair to s.serviceName)) {
                        pending.addLast(pair to s)
                        resolve()
                    }
                }
            }
            override fun onServiceLost(s: NsdServiceInfo) {
                main.post {
                    val key = pair to s.serviceName
                    names.remove(key)
                    endpoints.remove(key)
                    publish(pair)
                }
            }
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, code: Int) {}
            override fun onStopDiscoveryFailed(t: String, code: Int) {}
        }
        val type = if (pair) "_adb-tls-pairing._tcp." else "_adb-tls-connect._tcp."
        runCatching { nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD,listener) }
        return listener
    }
    private val listeners = listOf(discover(true), discover(false))
    override fun close() {
        closed = true
        listeners.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
    }
}
