package dev.local.webcast

import org.junit.Assert.*
import org.junit.Test
import java.io.*
import java.nio.*
import io.github.muntashirakon.adb.MouseWire

class MouseInputTest {
    @Test fun privateEndpointOnly() {
        for (bad in listOf("192.168.0.1:5555", "192.168.0.1:67890","10.0.0.256:1243",
            "10.1.0.5:12","127.0.0.1:34254","http://10.0.0.1:5554", "172.32.0.1:4242",
            "10.0.0.1:30211/run", "1.2.3.4:4567", "192.168.0.01:36999"))
            assertNull(bad,TvEndpoint.parse(bad))
        assertEquals(TvEndpoint("192.168.50.25",35637),TvEndpoint.parse("192.168.50.25:35637"))
    }

    @Test fun orderedReports() {
        val b = MotionBuffer()
        b.move(.55f,-.5f)
        assertNull(b.next())
        b.move(.6f,-.7f)
        b.click()
        b.move(12f,2f)
        val first = b.next()!!
        assertTrue(first.contains("[0,1,255,0]"))
        assertTrue(first.endsWith(MouseInput.click))
        assertEquals(MouseInput.report(12,2),b.next())
        assertNull(b.next())
        b.move(320f,-450f, -1)
        assertTrue(b.next()!!.contains("[0,127,129,255]"))
        b.move(6f,7f,time=1L)
        assertNull(b.next(200_000_000L))
        assertEquals(3, MouseInput.click.trim().lines().size)
        assertTrue(MouseInput.click.endsWith(MouseInput.report()))
    }

    @Test fun wristRejectsNoiseAndFrameGaps() {
        val w = WristMotion()
        val b = MotionBuffer()
        w.gravity(0f,0f,9.8f)
        fun sample(t: Long,z: Float) = w.step(0f,0f,z,t*10_000_000L,0,760f,b)
        for (i in 1L..40) sample(i,.01f)
        assertNull(b.next())
        sample(41,-1f)
        assertTrue(b.next()!!.contains("[0,7,0,0]"))
        sample(90,4f)
        assertNull(b.next())
    }

    private fun frame(tag:String, a:Int=0, b:Int=0, data:String=""):ByteArray {
        val c=ByteBuffer.wrap(tag.toByteArray()).order(ByteOrder.LITTLE_ENDIAN).int
        return ByteBuffer.allocate(24+data.length).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(c).putInt(a).putInt(b).putInt(data.length).putInt(0).putInt(c.inv()).put(data.toByteArray()).array()
    }

    @Test fun onlyTlsAndFixedHidInput() {
        val output=ByteArrayOutputStream()
        val ok=frame("OKAY",7,1)
        val replies=frame("STLS")+frame("CNXN",0x01000001,4096,"device::features=cmd")+ok+ok+ok
        val wire=MouseWire(replies.inputStream(),output)
        wire.startTls()
        wire.welcome()
        wire.register()
        wire.write(MouseInput.click)
        val stream=output.toString("ISO-8859-1")
        assertTrue(stream.contains("exec:hid -\u0000"))
        assertTrue(stream.contains(MouseInput.register))
        assertTrue(stream.endsWith(MouseInput.click))
    }

    @Test fun threeIsolatedQueriesOnOneTransport() {
        val packets = ByteArrayOutputStream()
        for (i in 1..3) {
            packets.write(frame("OKAY",i+5,i))
            packets.write(frame("WRTE",i+5,i,"result$i"))
            packets.write(frame("CLSE",i+5,i))
        }
        val out = ByteArrayOutputStream()
        val wire = MouseWire(packets.toByteArray().inputStream(),out)
        for (i in 1..3) assertEquals("result$i",wire.query(TvOperation.inspect))
        assertTrue(runCatching { wire.register() }.isFailure)
        assertTrue(runCatching { wire.query(TvOperation.inspect) }.isFailure)
        assertEquals(3,Regex("CLSE").findAll(out.toString("ISO-8859-1")).count())
    }

    @Test fun refusePlaintextAndClosedStream() {
        for (tag in listOf("CNXN","AUTH","CLSE")) {
            val out=ByteArrayOutputStream()
            val wire=MouseWire(frame(tag).inputStream(),out)
            assertTrue(runCatching { wire.startTls() }.isFailure)
            assertFalse(out.toString().contains("hid -"))
        }
        val wire=MouseWire((frame("OKAY",7,1)+frame("CLSE",7,1)).inputStream(),ByteArrayOutputStream())
        assertTrue(runCatching { wire.register() }.isFailure)
    }
}
