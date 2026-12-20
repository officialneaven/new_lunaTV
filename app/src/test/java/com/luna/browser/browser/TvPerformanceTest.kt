package com.luna.browser.browser

import org.junit.Assert.*
import org.junit.Test

class TvPerformanceTest {
    private val normal = TvMemory(670,2400,300,false)
    private val high = TvMemory(1100,2400,300,false)
    private val low = TvMemory(220,2400,300,true)

    @Test fun budgetProtectsVideoAndSplitView() {
        val policy = TvPerformance(false)
        assertEquals(2,policy.budget("auto",normal,0,false,false))
        assertEquals(3,policy.budget("speed",normal,0,false,false))
        for (mode in listOf("auto","cinema","speed","eco")) {
            assertEquals(1,policy.budget(mode,normal,0,false,true))
            assertEquals(1,policy.budget(mode,low,0,false,false))
            assertEquals(2,policy.budget(mode,low,0,true,true))
        }
        assertEquals(2,TvPerformance(true).budget("speed",high,0,false,false))
        assertEquals(2,policy.budget("speed",null,0,false,false))
    }

    @Test fun waitsForSustainedRecoveryAndNeverEvictsBothPanes() {
        val policy = TvPerformance(false)
        fun sample(time: Long, m: TvMemory) = policy.budget("auto",m,time,false,false)
        assertEquals(2,sample(0,high))
        assertEquals(2,sample(19_999,high))
        assertEquals(3,sample(20_000,high))
        assertEquals(1,sample(21_000,low))
        assertEquals(2,sample(22_000,high))
        assertNull(TabPolicy.victim(listOf(TabPolicy.LiveTab(0,0),TabPolicy.LiveTab(1,10)),2,setOf(0,1),1))
    }

    @Test fun controlsAndBufferingStayResponsive() {
        assertEquals(600L,TvPerformance.pollMs("eco",true,false))
        assertEquals(600L,TvPerformance.pollMs("auto",false,true))
        assertEquals(2000L,TvPerformance.pollMs("cinema",false,false))
        assertEquals(3000L,TvPerformance.pollMs("eco",false,false))
    }
}
