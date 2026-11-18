package id.byremote.tv.driver.atv

import com.google.polo.wire.protobuf.PoloProto.ConfigurationAck
import com.google.polo.wire.protobuf.PoloProto.Options
import com.google.polo.wire.protobuf.PoloProto.OuterMessage
import com.google.polo.wire.protobuf.PoloProto.OuterMessage.Status
import com.google.polo.wire.protobuf.PoloProto.PairingRequestAck
import com.google.polo.wire.protobuf.PoloProto.SecretAck
import id.byremote.tv.protocol.FrameDecoder
import id.byremote.tv.protocol.Framing
import id.byremote.tv.protocol.RemoteFeature
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import remote.Remotemessage.RemoteAppInfo
import remote.Remotemessage.RemoteConfigure
import remote.Remotemessage.RemoteDeviceInfo
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteImeKeyInject
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemotePingRequest
import remote.Remotemessage.RemoteSetActive
import remote.Remotemessage.RemoteStart
import remote.Remotemessage.RemoteTextFieldStatus
import remote.Remotemessage.RemoteVoiceBegin
import java.math.BigInteger
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Date
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/** Hanya untuk tes: pembuat identitas RSA self-signed. */
object TestPki {
    fun ecIdentity(cn: String): ClientIdentity {
        val kp = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val name = X500Name("CN=$cn")
        val now = System.currentTimeMillis()
        val builder = JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now), Date(now - 86_400_000L), Date(now + 86_400_000L), name, kp.public)
        return ClientIdentity(kp.private, JcaX509CertificateConverter().getCertificate(builder.build(JcaContentSignerBuilder("SHA256withECDSA").build(kp.private))))
    }

    fun identity(cn: String): ClientIdentity {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val name = X500Name("CN=$cn")
        val now = System.currentTimeMillis()
        val builder = JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now), Date(now - 86_400_000L), Date(now + 365L * 86_400_000L), name, kp.public)
        val cert = JcaX509CertificateConverter().getCertificate(builder.build(JcaContentSignerBuilder("SHA256withRSA").build(kp.private)))
        return ClientIdentity(kp.private, cert)
    }
}

/** TV palsu: pairing (polo) dan kontrol (Remote v2) lewat TLS dengan autentikasi klien. Hanya untuk tes. */
class MockTv(private val identity: ClientIdentity) : AutoCloseable {
    @Volatile var startOn = true
    @Volatile var sendStart = true
    @Volatile var forceBadSecret = false
    /** Bila diisi, KEYCODE_SEARCH dijawab `voice_begin` dengan id ini. */
    @Volatile var voiceSessionId: Int? = null
    @Volatile var imeCounter = 0
    @Volatile var imeFieldCounter = 0
    @Volatile var displayedCode: String? = null
    /** Bila true, TV berhenti membaca dari klien (simulasi TV macet: buffer TCP klien akan penuh). */
    @Volatile var stallReads = false
    /** Menunda handshake TLS sisi TV pada koneksi kontrol (membuka jendela balapan close() saat open()). */
    @Volatile var handshakeDelayMs = 0L
    val pongs = LinkedBlockingQueue<Int>()
    /** Turun ke nol saat TV melihat klien menutup koneksi kontrol (EOF). */
    val clientClosed = java.util.concurrent.CountDownLatch(1)

    val keys = LinkedBlockingQueue<Pair<RemoteKeyCode, RemoteDirection>>()
    val texts = LinkedBlockingQueue<Triple<String, Int, Int>>()
    val voiceEvents = LinkedBlockingQueue<String>()
    val secretsSeen = LinkedBlockingQueue<ByteArray>()
    @Volatile private var clientSocket: Socket? = null
    @Volatile private var clientOut: java.io.OutputStream? = null

    private val servers = mutableListOf<ServerSocket>()
    val pairingPort: Int get() = servers[0].localPort
    val controlPort: Int get() = servers[1].localPort
    val wakePort: Int get() = servers[2].localPort
    val wakeConnections = LinkedBlockingQueue<Unit>()

    init {
        val ks = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry("tv", identity.privateKey, CharArray(0), arrayOf(identity.certificate))
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, CharArray(0)) }
        val acceptAllClients = object : X509TrustManager { // hanya tes: TV sungguhan menerima sertifikat klien self-signed
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ctx = SSLContext.getInstance("TLS").apply { init(kmf.keyManagers, arrayOf<TrustManager>(acceptAllClients), null) }
        repeat(3) {
            val s = ctx.serverSocketFactory.createServerSocket(0) as SSLServerSocket
            s.needClientAuth = true
            servers += s
        }
        listen(servers[0]) { pairing(it) }
        listen(servers[1]) { control(it) }
        listen(servers[2]) { wakeConnections.add(Unit); it.inputStream.read() }
    }

    private fun listen(server: ServerSocket, handler: (SSLSocket) -> Unit) {
        Thread {
            while (!server.isClosed) {
                val sock = try { server.accept() as SSLSocket } catch (_: java.io.IOException) { return@Thread }
                Thread {
                    try { handler(sock) } catch (_: java.io.IOException) { /* klien menutup: normal di tes */ } finally { sock.close() }
                }.apply { isDaemon = true }.start()
            }
        }.apply { isDaemon = true }.start()
    }

    private fun frames(sock: Socket, onFrame: (ByteArray) -> Unit) {
        val decoder = FrameDecoder()
        val buf = ByteArray(8192)
        while (true) {
            while (stallReads) Thread.sleep(20)
            val n = sock.getInputStream().read(buf)
            if (n < 0) return
            decoder.feed(buf.copyOf(n)).forEach(onFrame)
        }
    }

    private fun write(out: java.io.OutputStream, bytes: ByteArray) = synchronized(out) { out.write(Framing.encode(bytes)); out.flush() }

    private fun pairing(sock: SSLSocket) {
        val out = sock.outputStream
        val client = sock.session.peerCertificates[0] as X509Certificate
        val ok = { b: OuterMessage.Builder -> b.setProtocolVersion(2).setStatus(Status.STATUS_OK) }
        frames(sock) { raw ->
            val msg = OuterMessage.parseFrom(raw)
            when {
                msg.hasPairingRequest() -> write(out, ok(OuterMessage.newBuilder()).setPairingRequestAck(PairingRequestAck.newBuilder().setServerName("MockTV")).build().toByteArray())
                msg.hasOptions() -> write(out, ok(OuterMessage.newBuilder()).setOptions(Options.newBuilder().setPreferredRole(Options.RoleType.ROLE_TYPE_OUTPUT)
                    .addOutputEncodings(Options.Encoding.newBuilder().setType(Options.Encoding.EncodingType.ENCODING_TYPE_HEXADECIMAL).setSymbolLength(6))).build().toByteArray())
                msg.hasConfiguration() -> {
                    displayedCode = codeFor(client, identity.certificate)
                    write(out, ok(OuterMessage.newBuilder()).setConfigurationAck(ConfigurationAck.getDefaultInstance()).build().toByteArray())
                }
                msg.hasSecret() -> {
                    secretsSeen.add(msg.secret.secret.toByteArray())
                    val expected = digest(client, identity.certificate, displayedCode!!.substring(2))
                    if (!forceBadSecret && msg.secret.secret.toByteArray().contentEquals(expected)) {
                        write(out, ok(OuterMessage.newBuilder()).setSecretAck(SecretAck.newBuilder().setSecret(msg.secret.secret)).build().toByteArray())
                    } else {
                        write(out, OuterMessage.newBuilder().setProtocolVersion(2).setStatus(Status.STATUS_BAD_SECRET).build().toByteArray())
                    }
                }
            }
        }
    }

    /** Rumus protokol ditulis ulang di sini secara independen dari kode produksi. */
    private fun digest(client: X509Certificate, server: X509Certificate, tailHex: String): ByteArray {
        fun unsigned(v: BigInteger): ByteArray { val r = v.toByteArray(); return if (r.size > 1 && r[0] == 0.toByte()) r.copyOfRange(1, r.size) else r }
        val c = client.publicKey as RSAPublicKey
        val s = server.publicKey as? RSAPublicKey ?: return ByteArray(32)
        return MessageDigest.getInstance("SHA-256").run {
            update(unsigned(c.modulus)); update(unsigned(c.publicExponent)); update(unsigned(s.modulus)); update(unsigned(s.publicExponent))
            update(tailHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()); digest()
        }
    }

    private fun codeFor(client: X509Certificate, server: X509Certificate): String =
        "%02x".format(digest(client, server, "a1b2")[0].toInt() and 0xFF) + "a1b2"

    private fun control(sock: SSLSocket) {
        try { controlSession(sock) } finally { clientClosed.countDown() } // juga bila tulis awal gagal karena klien sudah menutup
    }

    private fun controlSession(sock: SSLSocket) {
        if (handshakeDelayMs > 0) Thread.sleep(handshakeDelayMs)
        val out = sock.outputStream
        clientSocket = sock; clientOut = out
        val all = RemoteFeature.PING or RemoteFeature.KEY or RemoteFeature.IME or RemoteFeature.VOICE or RemoteFeature.POWER or RemoteFeature.VOLUME or RemoteFeature.APP_LINK
        write(out, RemoteMessage.newBuilder().setRemoteConfigure(RemoteConfigure.newBuilder().setCode1(all)
            .setDeviceInfo(RemoteDeviceInfo.newBuilder().setVendor("Mock").setModel("TV").setAppVersion("1"))).build().toByteArray())
        write(out, RemoteMessage.newBuilder().setRemoteSetActive(RemoteSetActive.newBuilder().setActive(all)).build().toByteArray())
        if (sendStart) {
            if (imeCounter != 0 || imeFieldCounter != 0) write(out, RemoteMessage.newBuilder().setRemoteImeKeyInject(RemoteImeKeyInject.newBuilder()
                .setAppInfo(RemoteAppInfo.newBuilder().setCounter(imeCounter).setAppPackage("com.mock"))
                .setTextFieldStatus(RemoteTextFieldStatus.newBuilder().setCounterField(imeFieldCounter))).build().toByteArray())
            write(out, RemoteMessage.newBuilder().setRemoteStart(RemoteStart.newBuilder().setStarted(startOn)).build().toByteArray())
        }
        controlFrames(sock, out)
    }

    private fun controlFrames(sock: SSLSocket, out: java.io.OutputStream) {
        frames(sock) { raw ->
            val msg = RemoteMessage.parseFrom(raw)
            when {
                msg.hasRemoteKeyInject() -> {
                    keys.add(msg.remoteKeyInject.keyCode to msg.remoteKeyInject.direction)
                    val id = voiceSessionId
                    if (msg.remoteKeyInject.keyCode == RemoteKeyCode.KEYCODE_SEARCH && id != null) {
                        write(out, RemoteMessage.newBuilder().setRemoteVoiceBegin(RemoteVoiceBegin.newBuilder().setSessionId(id)).build().toByteArray())
                    }
                }
                msg.hasRemotePingResponse() -> pongs.add(msg.remotePingResponse.val1)
                msg.hasRemoteImeBatchEdit() -> texts.add(Triple(msg.remoteImeBatchEdit.getEditInfo(0).textFieldStatus.value, msg.remoteImeBatchEdit.imeCounter, msg.remoteImeBatchEdit.fieldCounter))
                msg.hasRemoteVoiceBegin() -> voiceEvents.add("begin:${msg.remoteVoiceBegin.sessionId}")
                msg.hasRemoteVoicePayload() -> voiceEvents.add("payload:${msg.remoteVoicePayload.sessionId}:${msg.remoteVoicePayload.samples.size()}")
                msg.hasRemoteVoiceEnd() -> voiceEvents.add("end:${msg.remoteVoiceEnd.sessionId}")
            }
        }
    }

    /**
     * Penghalang urutan: kirim ping lalu tunggu pong-nya. Karena klien memproses frame berurutan, semua yang dikirim klien
     * sebelum pong sudah terbaca TV. Dipakai untuk asersi negatif ("tidak ada event") tanpa menunggu waktu nyata.
     */
    fun barrier(id: Int = 7_777): Boolean { ping(id); return generateSequence { pongs.poll(3, TimeUnit.SECONDS) }.take(50).any { it == id } }
    fun ping(value: Int) = clientOut?.let { write(it, RemoteMessage.newBuilder().setRemotePingRequest(RemotePingRequest.newBuilder().setVal1(value)).build().toByteArray()) }
    fun dropClient() { clientSocket?.close() }
    fun <T> LinkedBlockingQueue<T>.next(ms: Long = 3000): T? = poll(ms, TimeUnit.MILLISECONDS)
    override fun close() { servers.forEach { it.close() }; dropClient() }
}
