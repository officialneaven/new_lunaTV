package dev.local.webcast

import dev.local.webcast.Swipe.Point
import org.junit.Assert.*
import org.junit.Test

class SwipeTest {
    @Test fun acceptOnlyThePrivateReceiverQr() {
        val ticket = "A".repeat(43)
        val valid = "http://192.168.50.25:8765/#pair=$ticket"
        assertEquals("192.168.50.25:8765",Target.fromQr(valid).host)
        for (bad in listOf(valid+"x",valid.replace("192.168.50.25","8.8.8.8"),
            valid.replace("8765","9999"), valid.replace("192.168.50.25","192.168.1.1@host"),"file:///etc")) {
            assertTrue(runCatching { Target.fromQr(bad) }.isFailure)
        }
    }
    private fun swipe() = Swipe(Point(40f,200f),Point(160f,210f),0)
    @Test fun parallelSwipeFiresOnce() {
        val s = swipe()
        assertFalse(s.moved(Point(40f,150f),Point(160f,160f),90))
        assertTrue(s.moved(Point(48f,90f),Point(158f,95f),170))
        assertFalse(s.down)
        assertFalse(s.moved(Point(48f,80f),Point(158f,85f),200))
    }
    @Test fun rejectPinchEvenIfItThenStraightens() {
        val s = swipe()
        assertFalse(s.moved(Point(75f,140f),Point(120f,152f),80))
        assertFalse(s.moved(Point(40f,80f),Point(160f,90f),130))
    }
    @Test fun twoFingersDownRequestPageOnlyOnce() {
        val s = swipe()
        assertFalse(s.moved(Point(40f,240f),Point(160f,248f),90))
        assertTrue(s.moved(Point(40f,310f),Point(160f,320f),180))
        assertTrue(s.down)
        assertFalse(s.moved(Point(40f,330f),Point(160f,340f),205))
    }
    @Test fun downwardPinchIsNotARequest() {
        val s = swipe()
        assertFalse(s.moved(Point(58f,298f),Point(108f,310f),135))
        assertFalse(s.moved(Point(40f,330f),Point(160f,340f),205))
    }
    @Test fun rejectSlowSidewaysAndSingleMovement() {
        assertFalse(swipe().moved(Point(40f,80f),Point(160f,90f),999))
        assertFalse(swipe().moved(Point(95f,80f),Point(215f,90f),180))
        assertFalse(swipe().moved(Point(40f,80f),Point(160f,210f),170))
    }
}
