package dev.local.webcast

import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.*

class TvToolsTest {
    private val listing = """
        APPS
        package:com.luna.browser.debug
        package:org.smarttube.beta
        package:org.example.keyboard
        package:org.example.launcher
        package:org.example.service
        TV
        com.luna.browser.debug/.MainActivity
        org.smarttube.beta/.SplashActivity
        org.example.keyboard/.Entry
        org.example.launcher/.Entry
        com.google.android.youtube.tv/.Main
        com.android.tv.settings/.MainSettings
        PROTECTED
        org.example.launcher/.Home
        org.example.keyboard/.InputMethod
        RUNNING
        USER RSS NAME
        u0_a12 276516 org.smarttube.beta
        u0_a12 800 org.smarttube.beta:playback
        u0_a55 1000 com.luna.browser.debug
        u0_a43 183544 com.google.android.apps.tv.launcherx
        u0_a10 25000 org.example.launcher
        u0_a11 25000 org.example.keyboard
        u0_a63 291624 com.google.android.youtube.tv
        u0_a91 120160 com.android.tv.settings
        u0_a66 11020 org.example.service
        u1_a13 10000 com.netflix.ninja
        END
    """.trimIndent()

    @Test fun visibleTasksProtectSystemAndServices() {
        val results = TvTasks.parse(listing)
        assertEquals(listOf("YouTube","SmartTube"),results.map { it.label })
        assertFalse(results.first().installed)
        assertEquals(277316L,results.last().rssKb)
        assertTrue(runCatching { TvTasks.parse(listing.removeSuffix("END")) }.isFailure)
        assertTrue(TvOperation.stop(results.last()).command.endsWith("org.smarttube.beta && echo STOPPED"))
    }

    @Test fun restrictedNamesCannotBeStopped() {
        for (name in listOf("com.luna.browser.debug","com.android.systemui","com.netflix.tokenmanager",
            "com.android.settings","dev.local.webcast","com.google.android.gms","foo.bar;id","app.bad\ncmd","a..b"))
            assertTrue(name,runCatching { TvOperation.stop(TvTask(name,true,42)) }.isFailure)
        assertFalse(TvTasks.allowed("org.example.app",false))
    }

    @Test fun idleTransportSleepsAndWakesForInput() = runBlocking {
        val pad = MotionBuffer()
        assertNull(pad.awaitReport(25))
        val waiter = async { pad.awaitReport(1500) }
        delay(30)
        assertFalse(waiter.isCompleted)
        pad.click()
        assertEquals(MouseInput.click,waiter.await())
        pad.move(5f,8f)
        pad.click()
        pad.discard()
        assertNull(pad.awaitReport(20))
    }
}
