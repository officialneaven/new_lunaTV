package com.luna.browser.remote

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList

/** Runs the real server on the loopback interface and talks to it like a phone would. */
class PhoneRemoteTest {
    // Every label the page uses (AppState.labels provides the same ones).
    private val PAGE_KEYS = listOf(
        "ph_tabs", "ph_tabs_err", "ph_split",
        "ph_title", "ph_pin", "ph_pair", "ph_hint", "ph_open", "ph_search", "ph_type", "ph_enter",
        "ph_sent", "ph_bad_pin", "ph_locked", "ph_nofield", "ph_tab_remote", "ph_tab_type", "ph_pad_dpad", "ph_pad_touch", "ph_pad_hint",
        "ph_share_ask", "ph_share_no", "ph_bm_title", "ph_bm_text", "ph_bm_copy", "ph_copied",
        "ph_tab_favs", "ph_fav_save", "ph_fav_saved", "ph_fav_empty", "ph_fav_remove", "ph_fav_confirm", "ph_fav_err",
    )
    private val calls = CopyOnWriteArrayList<Pair<RemoteAction, String>>()
    private val requested = CopyOnWriteArrayList<Handoff.Peer>()
    private lateinit var remote: PhoneRemote

    @Before fun start() {
        remote = PhoneRemote(
            pin = { "4321" },
            labels = { PAGE_KEYS.associateWith { "text-$it" } + mapOf("ph_title" to "Luna <remote>", "ph_hint" to "Address \"or\" search") },
            perform = { a, t, done -> calls += a to t; done(a != RemoteAction.Type) },
            budgetMs = 500,
            askForPage = { requested += it },
            idleMs = 1500,
            favorites = { """[{"t":"Sintel <1>","u":"https://example.com/sintel"}]""" },
        )
        remote.start()
        val end = System.currentTimeMillis() + 3000
        while (remote.port == 0 && System.currentTimeMillis() < end) Thread.sleep(20)
        assertTrue("server did not start", remote.port != 0)
    }

    @After fun stop() = remote.stop()

    private fun get(path: String): Pair<Int, String> {
        val c = URL("http://127.0.0.1:${remote.port}$path").openConnection() as HttpURLConnection
        return c.responseCode to (if (c.responseCode < 400) c.inputStream else c.errorStream).readBytes().toString(Charsets.UTF_8)
    }

    private fun post(body: String): Pair<Int, String> {
        val c = URL("http://127.0.0.1:${remote.port}/api").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.outputStream.use { it.write(body.toByteArray()) }
        return c.responseCode to (if (c.responseCode < 400) c.inputStream else c.errorStream).readBytes().toString(Charsets.UTF_8)
    }

    @Test fun airTicketIsOneTimeAndDoesNotReplaceQr() {
        val qr = remote.pairing.issue()
        val air = remote.pairing.issueAirTicket()
        assertEquals(200, post("act=pair&pin=$air").first)
        assertEquals(401, post("act=pair&pin=$air").first)
        assertEquals(200, post("act=pair&pin=$qr").first)
        var now = 0L
        val grants = Pairing { now }
        val expired = grants.issueAirTicket()
        now = 15000
        assertEquals(null,grants.redeem(expired))
        val revoked = grants.issueAirTicket()
        grants.clear()
        assertEquals(null,grants.redeem(revoked))
    }

    @Test fun servesThePageWithEscapedLabels() {
        val (code, html) = get("/")
        assertEquals(200, code)
        assertTrue(html.contains("Luna &lt;remote&gt;"))
        assertTrue(html.contains("Address &quot;or&quot; search"))
        assertTrue(!html.contains("{{"))
    }

    @Test fun pageOffersSharedLinksOnlyAfterAConfirmingTap() {
        val html = get("/").second
        // A link arrives in the #fragment, is shown and sent only when the viewer taps; it never auto-sends.
        assertTrue(html.contains("id=\"shareGo\""))
        assertTrue(html.contains("open=([^&]+)"))
        assertTrue(html.contains("/^https?:"))
        assertTrue(html.contains("location.origin"))
    }

    @Test fun favoritesAreListedOnlyForAPairedPhone() {
        val (code, body) = post("pin=4321&act=favs")
        assertEquals(200, code)
        val o = org.json.JSONObject(body)
        assertTrue(o.getBoolean("ok"))
        assertEquals("https://example.com/sintel", o.getJSONArray("favs").getJSONObject(0).getString("u"))
        assertEquals(401, post("pin=0000&act=favs").first)
        assertEquals(401, post("act=favs").first)
        assertTrue("listing never runs an app action", calls.isEmpty())
    }

    @Test fun savingAndRemovingFavoritesReachTheApp() {
        assertEquals(200, post("pin=4321&act=fa&text=https%3A%2F%2Fexample.com%2Fa%0AMy%20title").first)
        assertEquals(200, post("pin=4321&act=fd&text=https%3A%2F%2Fexample.com%2Fa").first)
        assertEquals(
            listOf(RemoteAction.FavAdd to "https://example.com/a${10.toChar()}My title", RemoteAction.FavDel to "https://example.com/a"),
            calls.toList(),
        )
        assertEquals(401, post("pin=1&act=fa&text=https%3A%2F%2Fexample.com%2F").first)
        assertEquals(400, post("pin=4321&act=fa&text=").first)
    }

    @Test fun unknownPathsAre404() = assertEquals(404, get("/admin").first)

    @Test fun returnJourneyIsQrOnlyAndRequiresExplicitPublish() {
        assertEquals(401, post("act=inbox").first)
        assertEquals(403, post("act=pull&pin=4321").first)
        assertTrue(requested.isEmpty())
        fun pair() = org.json.JSONObject(post("act=pair&pin=" + remote.pairing.issue()).second).getString("session")
        val a = pair()
        val b = pair()
        fun checkInbox(key: String) = org.json.JSONObject(post("act=inbox&pin=$key").second).getString("page")
        assertEquals("",checkInbox(b))
        assertEquals(200,post("act=pull&pin=$a").first)
        assertEquals(409,post("act=pull&pin=$a").first)
        assertEquals("",checkInbox(a))
        val message = "4570\nhttps://example.org/read"
        assertTrue(remote.handoff.send(requested.single(),message))
        assertEquals("",checkInbox(b))
        val received = checkInbox(a)
        assertEquals("https://example.org/read" to 4570,dev.local.cast.Session.position(received))
        assertEquals("",checkInbox(a))
        remote.pairing.clear()
        assertEquals(401,post("act=inbox&pin=$a").first)
    }

    @Test fun backgroundPhonesAndStaleParcelsAreDropped() {
        var time = 0L
        val pairing = Pairing { time }
        val box = Handoff(pairing) { time }
        val token = pairing.redeem(pairing.issue())!!
        val phone = box.online(token,"192.168.1.5")!!
        assertEquals(null,box.online(token,"192.168.1.6"))
        assertTrue(box.send(phone,"page"))
        time = 8100
        assertEquals(null,box.collect(phone))
        time = 9500
        assertTrue(box.recipients().isEmpty())
        assertTrue(!box.send(phone,"stale"))
        val fresh = box.online(token,"192.168.1.5")!!
        assertTrue(box.send(fresh,"page"))
        box.clear()
        assertEquals(null,box.collect(fresh))
    }

    @Test fun ticketsAreSingleUseAndDoNotExposeThePin() {
        val ticket = remote.pairing.issue()
        val exchange = "act=pair&pin=$ticket"
        assertEquals(401,post("act=ping&pin=$ticket").first)
        val result = org.json.JSONObject(post(exchange).second)
        val token = result.getString("session")
        assertTrue(token.length == 43 && token != ticket)
        assertEquals(401,post(exchange).first)
        assertEquals(200,post("act=ping&pin=$token").first)
        remote.pairing.clear()
        assertEquals(401,post("act=ping&pin=$token").first)
    }

    @Test fun ticketsExpireWithoutRelyingOnScreenRefresh() {
        var time = 0L
        val p = Pairing { time }
        val first = p.issue()
        time = 90001
        assertEquals(null,p.redeem(first))
        val fresh = p.issue()
        p.hide()
        assertEquals(null,p.redeem(fresh))
        val key = p.redeem(p.issue())!!
        time += 8 * 3600000L
        assertTrue(!p.valid(key))
    }

    @Test fun splitAndScrollAreLimitedToValidWebPages() {
        assertEquals(401,post("act=split&text=https://example.org%0Ahttps://example.net").first)
        val split = "pin=4321&act=split&text=https://example.org"
        assertEquals(400,post(split).first)
        assertEquals(400,post("$split%0Ahttps://example.org").first)
        assertEquals(200,post("$split%0Ahttps://example.net").first)
        assertEquals(RemoteAction.Split, calls.single().first)
        for (bad in listOf("-1","10001","NaN","1);alert(1)")) {
            assertEquals(400,post("pin=4321&act=position&text=$bad%0Ahttps://example.org").first)
        }
        assertEquals(200,post("pin=4321&act=position&text=234%0Ahttps://example.org").first)
        assertEquals(RemoteAction.Position, calls.last().first)
    }

    @Test fun groupsAreAuthenticatedAndAtomic() {
        val group = "act=tabs&text=https://example.org%0Ahttps://example.net"
        assertEquals(401, post(group).first)
        for (bad in listOf("javascript:x", "file:///data", "https://me:secret@host", "not-a-page", "http:///")) {
            assertEquals(400, post("pin=4321&$group%0A$bad").first)
        }
        assertEquals(400, post("pin=4321&act=tabs&text=" + "https://x.org%0A".repeat(9)).first)
        assertTrue(calls.isEmpty())
        assertEquals(200, post("pin=4321&$group").first)
        assertEquals(RemoteAction.Tabs to "https://example.org\nhttps://example.net", calls.single())
    }

    @Test fun castRequiresPairingAndBoundedVideoOffer() {
        assertEquals(401, post("act=cast&text=a").first)
        assertEquals(400, post("pin=4321&act=cast&text=a").first)
        fun pack(s: String): String {
            val out = java.io.ByteArrayOutputStream()
            java.util.zip.GZIPOutputStream(out).use { it.write(s.toByteArray()) }
            return java.util.Base64.getUrlEncoder().encodeToString(out.toByteArray())
        }
        val sdp = "v=0\r\nm=video 9 UDP/TLS/RTP/SAVPF 96\r\na=fingerprint:sha-256 AA\r\n"
        assertEquals(400, post("pin=4321&act=cast&text=" + pack(sdp + "b".repeat(33000))).first)
        assertEquals(409, post("pin=4321&act=cast&text=" + pack(sdp)).first)
        val filtered = dev.local.cast.Session.offer(pack(sdp + "a=candidate:0 1 udp 1 192.168.1.50 1234 typ host\r\n"),"127.0.0.1")
        assertEquals(sdp, filtered)
    }

    @Test fun rightPinRunsTheAction() {
        val (code, body) = post("pin=4321&act=open&text=" + java.net.URLEncoder.encode("phim hay", "UTF-8"))
        assertEquals(200, code)
        assertTrue(body.contains("\"ok\":true"))
        assertEquals(listOf(RemoteAction.Open to "phim hay"), calls.toList())
    }

    @Test fun wrongPinIsRejectedAndNothingRuns() {
        assertEquals(401, post("pin=0000&act=open&text=x").first)
        assertEquals(401, post("act=open&text=x").first)
        assertTrue(calls.isEmpty())
    }

    @Test fun repeatedWrongPinsLockEvenTheRightOne() {
        repeat(5) { post("pin=1&act=ping") }
        assertEquals(429, post("pin=4321&act=ping").first)
        assertTrue(calls.isEmpty())
    }

    @Test fun failedActionIsReportedToThePhone() {
        val (code, body) = post("pin=4321&act=type&text=hello")
        assertEquals(200, code)
        assertTrue(body.contains("\"ok\":false"))
        assertTrue(body.contains("nofield"))
    }

    @Test fun clientsThatStallDontBlockTheServer() {
        // More half-sent requests than there are workers: each is dropped once its time budget is spent.
        val stalled = List(6) { java.net.Socket("127.0.0.1", remote.port).also { it.getOutputStream().write("GET / HT".toByteArray()) } }
        Thread.sleep(900)
        assertEquals(200, get("/").first)
        stalled.forEach { it.close() }
    }

    @Test fun oversizedHeadersAreDropped() {
        java.net.Socket("127.0.0.1", remote.port).use {
            it.soTimeout = 2000
            val crlf = "\r\n"
            it.getOutputStream().write(("GET / HTTP/1.1${crlf}X: " + "a".repeat(20_000) + crlf + crlf).toByteArray())
            assertTrue(it.getInputStream().read() == -1)   // closed without an answer
        }
        assertEquals(200, get("/").first)
    }

    @Test fun padKeysReachTheApp() {
        assertEquals(200, post("pin=4321&act=kd&text=DPAD_UP").first)
        assertEquals(200, post("pin=4321&act=ku&text=DPAD_UP").first)
        assertEquals(200, post("pin=4321&act=key&text=BACK").first)
        assertEquals(200, post("pin=4321&act=vol&text=up").first)
        assertEquals(200, post("pin=4321&act=home").first)   // no text needed
        assertEquals(
            listOf(
                RemoteAction.KeyDown to "DPAD_UP", RemoteAction.KeyUp to "DPAD_UP", RemoteAction.Key to "BACK",
                RemoteAction.Volume to "up", RemoteAction.Home to "",
            ),
            calls.toList(),
        )
    }

    @Test fun touchpadActionsReachTheApp() {
        assertEquals(200, post("pin=4321&act=mv&text=12%2C-7").first)
        assertEquals(200, post("pin=4321&act=sc&text=0%2C40").first)
        assertEquals(200, post("pin=4321&act=tap").first)          // a tap needs no text
        assertEquals(
            listOf(RemoteAction.Move to "12,-7", RemoteAction.Scroll to "0,40", RemoteAction.Tap to ""),
            calls.toList(),
        )
        assertEquals(401, post("pin=1&act=mv&text=1%2C1").first)
    }

    @Test fun oneConnectionServesManyRequests() {
        // A phone keeps its connection open, so each touchpad movement doesn't pay for a new TCP handshake.
        java.net.Socket("127.0.0.1", remote.port).use { sock ->
            sock.soTimeout = 3000
            val out = sock.getOutputStream()
            val inp = sock.getInputStream().bufferedReader(Charsets.ISO_8859_1)
            repeat(5) { n ->
                val body = "pin=4321&act=mv&text=$n%2C0"
                out.write(("POST /api HTTP/1.1\r\nHost: x\r\nContent-Length: ${body.length}\r\n\r\n$body").toByteArray())
                out.flush()
                val status = inp.readLine()
                assertTrue("request $n: $status", status.startsWith("HTTP/1.1 200"))
                var length = 0
                while (true) {
                    val h = inp.readLine()
                    if (h.isEmpty()) break
                    if (h.startsWith("Content-Length:", ignoreCase = true)) length = h.substringAfter(':').trim().toInt()
                }
                inp.skip(length.toLong())
            }
        }
        assertEquals(5, calls.size)
    }

    @Test fun idleConnectionsAreClosedAndStoppingClosesThemAll() {
        val idle = java.net.Socket("127.0.0.1", remote.port)
        idle.soTimeout = 4000
        idle.getOutputStream().write("GET / HTTP/1.1\r\nHost: x\r\n\r\n".toByteArray())
        val inp = idle.getInputStream()
        while (inp.available() == 0) Thread.sleep(10)          // the page arrived: the connection is now idle
        remote.stop()                                           // ...and stopping the remote must end it too
        var closed = false
        val end = System.currentTimeMillis() + 3000
        while (!closed && System.currentTimeMillis() < end) {
            try { closed = inp.read() == -1 } catch (e: java.net.SocketException) { closed = true } catch (e: java.net.SocketTimeoutException) { }
        }
        assertTrue("connection stayed open after stop()", closed)
        idle.close()
    }

    @Test fun padKeysNeedThePin() {
        assertEquals(401, post("pin=1&act=kd&text=DPAD_UP").first)
        assertEquals(400, post("pin=4321&act=key&text=").first)
        assertTrue(calls.isEmpty())
    }

    @Test fun badRequestsAreRefused() {
        assertEquals(400, post("pin=4321&act=format-disk").first)
        assertEquals(400, post("pin=4321&act=open&text=").first)
    }
}
