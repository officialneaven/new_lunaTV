package com.luna.browser.remote

import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

/** Memory only. A photographed QR expires even if the UI thread is suspended. */
class Pairing(private val now: () -> Long = { TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) }) {
    private val rng = SecureRandom()
    private fun token() = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(rng::nextBytes))
    private var ticket: String? = null
    private var expiry = 0L
    private var airTicket: String? = null
    private var airExpiry = 0L
    @Synchronized fun issueAirTicket(): String {
        airExpiry = now() + 15_000
        return token().also { airTicket = it }
    }
    private val sessions = linkedMapOf<String, Long>()
    @Synchronized fun issue(): String {
        expiry = now() + 90000
        return token().also { ticket = it }
    }
    @Synchronized fun current(value: String) = value == ticket && now() < expiry
    @Synchronized fun hide() { ticket = null }
    @Synchronized fun clear() { hide(); airTicket = null; sessions.clear() }
    @Synchronized fun redeem(value: String): String? {
        if (airTicket == value && now() < airExpiry) airTicket = null
        else if (current(value)) hide()
        else return null
        sessions.entries.removeAll { it.value <= now() }
        if (sessions.size >= 8) sessions.remove(sessions.keys.first())
        return token().also { sessions[it] = now() + 8 * 60 * 60 * 1000 }
    }
    @Synchronized fun valid(value: String) = sessions[value]?.let { it > now() } == true
}
