package io.github.muntashirakon.adb

import dev.local.webcast.MouseInput
import dev.local.webcast.TvOperation
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Use the library's package-private framing from the pinned 3.1.1 release.
 * STLS only. Dedicated HID stream or sequential, short-lived TV queries.
 */
internal class MouseWire(private val input: InputStream, private val out: OutputStream) {
    private var peer = 0
    private var stream = 0
    private fun receive() = AdbProtocol.Message.parse(input, AdbProtocol.A_VERSION_SKIP_CHECKSUM, 1024*1024)
    private fun send(packet: ByteArray) { out.write(packet); out.flush() }

    fun startTls() {
        send(AdbProtocol.generateConnect(34))
        check(receive().command == AdbProtocol.A_STLS)
        send(AdbProtocol.generateStls())
    }

    fun welcome() {
        val reply = receive()
        check(reply.command == AdbProtocol.A_CNXN && reply.arg1 >= 4096)
        check(reply.payload?.decodeToString()?.startsWith("device::") == true)
    }

    fun register() {
        check(stream == 0 && peer == 0)
        send(AdbProtocol.generateOpen(1, "exec:hid -"))
        val reply = receive()
        check(reply.command == AdbProtocol.A_OKAY && reply.arg1 == 1 && reply.arg0 != 0)
        peer = reply.arg0
        write(MouseInput.register)
    }

    fun query(operation: TvOperation): String {
        check(peer == 0 && stream < 3)
        val local = ++stream
        send(AdbProtocol.generateOpen(local, "exec:" + operation.command))
        val open = receive()
        check(open.command == AdbProtocol.A_OKAY && open.arg1 == local && open.arg0 != 0)
        peer = open.arg0
        val bytes = ByteArrayOutputStream()
        repeat(256) {
            val msg = receive()
            check(msg.arg1 == local && msg.arg0 == peer)
            if (msg.command == AdbProtocol.A_CLSE) {
                send(AdbProtocol.generateClose(local,peer))
                peer = 0
                return bytes.toString("UTF-8").replace("\r","").trim()
            }
            check(msg.command == AdbProtocol.A_WRTE && bytes.size() + msg.dataLength <= 192*1024)
            if (msg.dataLength > 0) bytes.write(msg.payload)
            send(AdbProtocol.generateReady(local,peer))
        }
        error("TV response too large")
    }

    fun write(reports: String) {
        check(peer != 0)
        val bytes = reports.encodeToByteArray()
        send(AdbProtocol.generateWrite(1, peer, bytes, 0, bytes.size))
        val ack = receive()
        check(ack.command == AdbProtocol.A_OKAY && ack.arg0 == peer && ack.arg1 == 1)
    }
}
