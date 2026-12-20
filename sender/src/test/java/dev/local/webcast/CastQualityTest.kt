package dev.local.webcast

import org.junit.Assert.*
import org.junit.Test

class CastQualityTest {
    @Test fun requiresPressureAndSustainedRecovery() {
        val q = CastQuality()
        assertFalse(q.observe("cpu"))
        assertFalse(q.observe(null))
        assertFalse(q.observe("bandwidth"))
        assertTrue(q.observe("bandwidth"))
        assertEquals(1200,q.longEdge)
        repeat(8) { q.observe("cpu") }
        assertEquals(960,q.longEdge)
        assertEquals(18,q.fps)
        repeat(5) { assertFalse(q.observe("none")) }
        assertTrue(q.observe("none"))
        assertEquals(24,q.fps)
        repeat(12) { q.observe("none") }
        assertEquals(1440,q.longEdge)
        assertEquals(30,q.fps)
    }
}
