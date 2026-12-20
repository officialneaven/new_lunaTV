package com.luna.browser.remote

import java.util.concurrent.TimeUnit

/** Short, single-recipient mailbox. A QR session must be present in the mobile browser. */
class Handoff(private val pairing: Pairing, private val now: () -> Long = {
    TimeUnit.NANOSECONDS.toMillis(System.nanoTime())
}) {
    class Peer(val key: String, val address: String, var seen: Long)
    private class Parcel(val owner: Peer, val text: String, val expires: Long)
    private val peers = mutableMapOf<String,Peer>()
    private var pending: Parcel? = null
    private var lastRequest: Long? = null

    @Synchronized fun clear() {
        pending = null
        peers.clear()
        lastRequest = null
    }

    private fun prune() {
        peers.entries.removeAll { !pairing.valid(it.key) || now() - it.value.seen > 9000 }
        pending?.let { if (now() >= it.expires || peers[it.owner.key] !== it.owner) pending = null }
    }

    @Synchronized fun online(key: String, address: String): Peer? {
        prune()
        if (!pairing.valid(key)) return null
        val peer = peers.getOrPut(key) { Peer(key,address,now()) }
        if (peer.address != address) return null
        peer.seen = now()
        return peer
    }
    @Synchronized fun recipients(): List<Peer> { prune(); return peers.values.toList() }
    @Synchronized fun mayAsk(): Boolean {
        if (lastRequest?.let { now()-it < 5000 } == true) return false
        lastRequest = now()
        return true
    }
    @Synchronized fun send(peer: Peer, text: String): Boolean {
        prune()
        if (peers[peer.key] !== peer || pending != null) return false
        pending = Parcel(peer,text,now()+8000)
        return true
    }
    @Synchronized fun collect(peer: Peer): String? {
        prune()
        val parcel = pending?.takeIf { it.owner === peer } ?: return null
        pending = null
        return parcel.text
    }
}
