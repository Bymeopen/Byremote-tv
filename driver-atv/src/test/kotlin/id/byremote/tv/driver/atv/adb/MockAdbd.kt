package id.byremote.tv.driver.atv.adb

import java.math.BigInteger
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** adbd tiruan: autentikasi sungguhan (verifikasi tanda tangan memakai kunci publik yang DIURAI dari blob androidpubkey), shell dengan WRTE berpotongan + OKAY. */
class MockAdbd(private val approve: Boolean = true, private val chunk: Int = 700, private val maxData: Int = 4096, private val outputFor: (String) -> String = { "keluaran:$it\n" }) : AutoCloseable {
    private val server = ServerSocket(0)
    val port: Int get() = server.localPort
    private val authorized = CopyOnWriteArrayList<java.security.PublicKey>()
    @Volatile var sawPublicKey = 0
    @Volatile var signatureAccepted = 0
    @Volatile var okaysFromClient = 0

    init { thread(isDaemon = true) { while (!server.isClosed) { val s = try { server.accept() } catch (_: Exception) { break }; thread(isDaemon = true) { runCatching { serve(s) } } } } }

    override fun close() { runCatching { server.close() } }

    private fun parsePublicKey(blob: ByteArray): java.security.PublicKey {
        val b64 = String(blob, Charsets.US_ASCII).substringBefore(' ')
        val raw = Base64.getDecoder().decode(b64)
        require(raw.size == 524) { "struct androidpubkey harus 524 byte" }
        val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        require(bb.int == 64)
        bb.int // n0inv
        val n = ByteArray(256); bb.get(n)
        val modulus = BigInteger(1, n.reversedArray())
        bb.position(4 + 4 + 256 + 256)
        return KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(modulus, BigInteger.valueOf(bb.int.toLong())))
    }

    private val prefix = byteArrayOf(0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14)
    private fun verifies(key: java.security.PublicKey, token: ByteArray, sig: ByteArray) =
        runCatching { Signature.getInstance("NONEwithRSA").run { initVerify(key); update(prefix + token); verify(sig) } }.getOrDefault(false)

    private fun serve(s: Socket) = s.use {
        val input = it.getInputStream(); val out = it.getOutputStream()
        val cnxn = AdbMessage.read(input); check(cnxn.command == AdbMessage.A_CNXN)
        var token = ByteArray(20).also { t -> SecureRandom().nextBytes(t) }
        AdbMessage.write(out, AdbMessage(AdbMessage.A_AUTH, AdbMessage.AUTH_TOKEN, 0, token))
        while (true) {
            val m = AdbMessage.read(input)
            check(m.command == AdbMessage.A_AUTH)
            if (m.arg0 == AdbMessage.AUTH_SIGNATURE) {
                if (authorized.any { k -> verifies(k, token, m.data) }) { signatureAccepted++; break }
                token = ByteArray(20).also { t -> SecureRandom().nextBytes(t) }
                AdbMessage.write(out, AdbMessage(AdbMessage.A_AUTH, AdbMessage.AUTH_TOKEN, 0, token))
            } else if (m.arg0 == AdbMessage.AUTH_RSAPUBLICKEY) {
                sawPublicKey++
                if (!approve) { Thread.sleep(60_000); return@use } // pengguna tak pernah menyetujui
                authorized += parsePublicKey(m.data); break
            }
        }
        AdbMessage.write(out, AdbMessage(AdbMessage.A_CNXN, AdbMessage.VERSION, maxData, "device::\u0000".toByteArray()))
        while (true) {
            val m = try { AdbMessage.read(input) } catch (_: Exception) { return@use }
            if (m.command == AdbMessage.A_OPEN) {
                val local = m.arg0; val remote = 100 + local
                val cmd = String(m.data).trimEnd('\u0000').removePrefix("shell:")
                AdbMessage.write(out, AdbMessage(AdbMessage.A_OKAY, remote, local))
                val bytes = outputFor(cmd).toByteArray()
                var off = 0
                while (off < bytes.size) {
                    val end = minOf(bytes.size, off + chunk)
                    AdbMessage.write(out, AdbMessage(AdbMessage.A_WRTE, remote, local, bytes.copyOfRange(off, end)))
                    val ack = AdbMessage.read(input); check(ack.command == AdbMessage.A_OKAY) { "klien harus membalas OKAY, dapat $ack" }; okaysFromClient++
                    off = end
                }
                AdbMessage.write(out, AdbMessage(AdbMessage.A_CLSE, remote, local))
                AdbMessage.read(input) // CLSE balasan klien
            }
        }
    }
}
