package dev.local.cast

import java.net.URI
import java.util.Base64
import java.util.zip.GZIPInputStream

object Session {
    fun position(text: String): Pair<String, Int>? {
        val parts = text.split('\n')
        if (parts.size != 2) return null
        val value = parts[0].toIntOrNull()?.takeIf { it in 0..10000 } ?: return null
        val page = pages(parts[1])?.singleOrNull() ?: return null
        return page to value
    }

    /** Validate the entire group before touching the tabs. Never accept partial or credentialed URLs. */
    fun pages(value: String): List<String>? {
        if (value.length > 6000) return null
        val lines = value.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size !in 1..8) return null
        for (line in lines) {
            val u = runCatching { URI(line) }.getOrNull() ?: return null
            if (u.scheme !in listOf("http", "https") || u.host == null || u.rawUserInfo != null ||
                u.port > 65535 || line.length > 2000) return null
        }
        return lines.distinct()
    }

    // Compact the offer so the existing 8 KiB request budget still applies. The TV never follows
    // candidate addresses supplied by another machine. The sender can also initiate ICE checks.
    fun offer(text: String, peer: String): String? = runCatching {
        val bytes = Base64.getUrlDecoder().decode(text)
        val buffer = ByteArray(32769)
        var n = 0
        GZIPInputStream(bytes.inputStream()).use { input ->
            while (n < buffer.size) {
                val k = input.read(buffer, n, buffer.size - n)
                if (k <= 0) break
                n += k
            }
        }
        require(n in 1..32768)
        val lines = String(buffer, 0, n, Charsets.UTF_8).lines()
        require(lines.first() == "v=0" && lines.single { it.startsWith("m=") }.startsWith("m=video "))
        require(lines.any { it.startsWith("a=fingerprint:sha-256 ") })
        lines.filter { line ->
            !line.startsWith("a=candidate:") || line.split(' ').let {
                it.size >= 8 && it[4] == peer && it[2].equals("udp", true) && it[7] == "host"
            }
        }.joinToString("\r\n")
    }.getOrNull()
}
