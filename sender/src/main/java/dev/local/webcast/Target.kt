package dev.local.webcast

import android.content.Intent
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Only the receiver on a private IPv4 LAN. Never follow a redirect with the PIN. */
internal class Target(val host: String, private val pin: String) {
    val qrPaired get() = pin.length == 43
    companion object {
        // In memory only. Never put a QR session in an exported activity result.
        var current: Target? = null
        fun fromQr(raw: String): Target {
            val parts = Regex("""http://([0-9.]+:[0-9]+)/#pair=([a-zA-Z0-9_-]{43})""").matchEntire(raw)
                ?: throw IllegalArgumentException("Unsupported QR")
            return Target(parts.groupValues[1], parts.groupValues[2])
        }
    }
    fun redeem() = Target(host, post("pair").getString("session"))
    init {
        val parts = host.substringBefore(':').split('.')
        require(parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 && it.toInt().toString() == it })
        require(parts[0] == "10" || host.startsWith("192.168.") || (parts[0] == "172" && parts[1].toInt() in 16..31))
        require(host.substringAfter(':', "").toIntOrNull() in 8765..8775)
        require(pin.matches(Regex("[0-9]{6}|[A-Za-z0-9_-]{43}")))
    }
    fun attach(intent: Intent) = intent.putExtra("host", host).putExtra("pin", pin)

    fun post(action: String, text: String = ""): JSONObject {
        val body = ("act=$action&pin=$pin&text=" + URLEncoder.encode(text, "UTF-8")).toByteArray()
        require(body.size <= 8192)
        val http = URL("http://$host/api").openConnection() as HttpURLConnection
        try {
            http.instanceFollowRedirects = false
            http.connectTimeout = 3500
            http.readTimeout = 7500
            http.requestMethod = "POST"
            http.doOutput = true
            http.setFixedLengthStreamingMode(body.size)
            http.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            http.outputStream.use { it.write(body) }
            require(http.responseCode == 200)
            val raw = http.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(raw).also { require(it.getBoolean("ok")) }
        } finally { http.disconnect() }
    }
}
