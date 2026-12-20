package dev.local.webcast

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.muntashirakon.adb.MouseWire
import io.github.muntashirakon.adb.PairingConnectionCtx
import kotlinx.coroutines.*
import java.io.Closeable
import java.net.InetSocketAddress
import java.net.Socket
import java.security.*
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.*

/** A dedicated, non-exportable client identity. ADB pairing is independent of Cast. */
internal object TvIdentity {
    private const val ALIAS = "luna-uhid-v1"

    @Synchronized private fun identity(): KeyStore.PrivateKeyEntry {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!store.containsAlias(ALIAS)) {
            val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setKeySize(2048)
                // The TLS provider may pass an already encoded digest to AndroidKeyStore.
                .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                    KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                .setCertificateNotAfter(Date(System.currentTimeMillis() + 10L*365*86400000))
                .build()
            KeyPairGenerator.getInstance("RSA","AndroidKeyStore").apply {
                initialize(spec)
                generateKeyPair()
            }
        }
        return store.getEntry(ALIAS,null) as KeyStore.PrivateKeyEntry
    }

    fun pair(tv: TvEndpoint, code: String) {
        require(code.matches(Regex("[0-9]{6}")))
        val key = identity()
        val bytes = code.encodeToByteArray()
        try {
            PairingConnectionCtx(tv.ip, tv.port, bytes, key.privateKey, key.certificate, "Luna-AirMouse").use {
                it.start()
            }
        } finally { bytes.fill(0) }
    }

    fun context(trust: TvTrust): SSLContext {
        val identity = identity()
        val manager = object : X509ExtendedKeyManager() {
            override fun getClientAliases(type: String?, issuers: Array<out Principal>?) =
                if (type == "RSA") arrayOf(ALIAS) else null
            override fun chooseClientAlias(types: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) =
                ALIAS.takeIf { types?.contains("RSA") == true }
            override fun getServerAliases(type: String?, issuers: Array<out Principal>?): Array<String>? = null
            override fun chooseServerAlias(type: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
            override fun getCertificateChain(alias: String?) =
                if (alias == ALIAS) arrayOf(identity.certificate as X509Certificate) else null
            override fun getPrivateKey(alias: String?) = identity.privateKey.takeIf { alias == ALIAS }
        }
        return SSLContext.getInstance("TLSv1.3").apply { init(arrayOf(manager),arrayOf(trust),null) }
    }
}

/** TOFU for the explicitly confirmed connection endpoint immediately after code pairing.
 * Never switch an existing pairing to a different server key without re-pairing. */
internal class TvTrust(private val expected: String?) : X509TrustManager {
    var fingerprint: String? = null
        private set
    override fun checkClientTrusted(chain: Array<out X509Certificate>?, type: String?) {
        throw CertificateException()
    }
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, type: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException()
        val id = android.util.Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(leaf.publicKey.encoded), android.util.Base64.NO_WRAP)
        if (expected != null && id != expected) throw CertificateException("TV identity changed")
        fingerprint = id
    }
    override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
}

internal suspend fun <T> Socket.tvSession(tv: TvEndpoint, pin: String?, action: suspend (MouseWire, String) -> T): T =
        use { plain ->
            plain.tcpNoDelay = true
            plain.soTimeout = 6000
            plain.connect(InetSocketAddress(tv.ip, tv.port), 4500)
            MouseWire(plain.getInputStream(),plain.getOutputStream()).startTls()
            val trust = TvTrust(pin)
            val ctx = TvIdentity.context(trust)
            val tls = ctx.socketFactory.createSocket(plain,tv.ip,tv.port,true) as SSLSocket
            tls.use {
                tls.enabledProtocols = arrayOf("TLSv1.3")
                tls.soTimeout = 6000
                tls.startHandshake()
                val wire = MouseWire(tls.inputStream,tls.outputStream)
                wire.welcome()
                currentCoroutineContext().ensureActive()
                action(wire,checkNotNull(trust.fingerprint))
            }
        }

internal class TvMouse : Closeable {
    val motion = MotionBuffer()
    private val socket = Socket()

    override fun close() { runCatching { socket.close() } }

    suspend fun run(tv: TvEndpoint, pin: String?, onReady: (String) -> Unit) {
        socket.tvSession(tv,pin) { wire, fingerprint ->
                wire.register()
                delay(1200)
                wire.write(MouseInput.report())
                withContext(Dispatchers.Main) { onReady(fingerprint) }
                while (currentCoroutineContext().isActive) {
                    // Sleep until input or a sparse connection check. No polling while idle.
                    val batch = motion.awaitReport(45_000)
                    currentCoroutineContext().ensureActive()
                    wire.write(batch ?: "\n")
                    if (batch != null) delay(12)
                }
        }
    }
}
