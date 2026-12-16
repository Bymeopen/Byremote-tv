package id.byremote.tv.driver.atv.adb

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

sealed interface AdbState {
    data object Connecting : AdbState
    data object Authenticating : AdbState
    /** Kunci belum dikenal TV: dialog "Izinkan debugging USB?" harus disetujui di layar TV. */
    data object WaitingForApproval : AdbState
    data object Running : AdbState
}

sealed interface AdbResult {
    /** [outputs] sejajar dengan perintah yang diminta; [truncated] bila ada keluaran yang dipotong di [AdbClient.maxBytes]. */
    class Output(val outputs: List<String>, val truncated: Boolean) : AdbResult
    data object ConnectFailed : AdbResult
    /** TV tidak menyetujui kunci dalam batas waktu (atau menolak). */
    data object NotApproved : AdbResult
    class ProtocolError(val reason: String) : AdbResult
}

/**
 * Klien ADB minimal lewat TCP (port 5555 "network debugging"): CNXN → AUTH (tanda tangan, lalu kunci publik bila belum dikenal) → OPEN shell → WRTE/OKAY → CLSE.
 * Hanya menjalankan perintah shell dan membaca keluarannya (mis. `logcat -d`); tidak ada dorong/tarik berkas dan tidak mendukung "Wireless debugging" berkode pairing (TLS).
 */
class AdbClient(
    private val key: AdbKey,
    private val connectTimeoutMs: Int = 5_000,
    /** Waktu menunggu pengguna menyetujui kunci di TV. */
    private val approvalWaitMs: Long = 30_000,
    /** Batas waktu baca per perintah. */
    private val readTimeoutMs: Int = 20_000,
    /** Batas total keluaran per perintah. */
    val maxBytes: Int = 4 * 1024 * 1024,
    private val label: String = "byremote@android",
    /** Aplikasi memberi soket yang sudah diikat ke jaringan Wi-Fi (bukan data seluler). */
    private val socketFactory: () -> Socket = { Socket() },
) {
    fun run(host: String, port: Int, commands: List<String>, onState: (AdbState) -> Unit = {}): AdbResult {
        onState(AdbState.Connecting)
        val socket = socketFactory()
        try {
            try { socket.connect(InetSocketAddress(host, port), connectTimeoutMs) } catch (e: IOException) { return AdbResult.ConnectFailed }
            socket.soTimeout = readTimeoutMs; socket.tcpNoDelay = true
            val input = socket.getInputStream(); val out = socket.getOutputStream()
            AdbMessage.write(out, AdbMessage(AdbMessage.A_CNXN, AdbMessage.VERSION, AdbMessage.MAX_DATA, "host::\u0000".toByteArray()))
            onState(AdbState.Authenticating)
            var maxData = AdbMessage.MAX_DATA
            var signed = false; var sentKey = false
            val deadlineOnKey = { socket.soTimeout = approvalWaitMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
            while (true) {
                val m = try { AdbMessage.read(input) } catch (e: SocketTimeoutException) { return if (sentKey) AdbResult.NotApproved else AdbResult.ProtocolError("TV tidak menjawab") }
                when {
                    m.command == AdbMessage.A_CNXN -> { maxData = m.arg1.coerceIn(1024, AdbMessage.MAX_DATA); break }
                    m.command == AdbMessage.A_AUTH && m.arg0 == AdbMessage.AUTH_TOKEN -> {
                        if (!signed) { AdbMessage.write(out, AdbMessage(AdbMessage.A_AUTH, AdbMessage.AUTH_SIGNATURE, 0, key.signToken(m.data))); signed = true }
                        else if (!sentKey) { AdbMessage.write(out, AdbMessage(AdbMessage.A_AUTH, AdbMessage.AUTH_RSAPUBLICKEY, 0, key.publicKeyMessage(label))); sentKey = true; deadlineOnKey(); onState(AdbState.WaitingForApproval) }
                        else return AdbResult.NotApproved // TV meminta token lagi setelah kunci dikirim: ditolak
                    }
                    else -> return AdbResult.ProtocolError("pesan tak terduga saat autentikasi: $m")
                }
            }
            socket.soTimeout = readTimeoutMs
            onState(AdbState.Running)
            val outputs = ArrayList<String>(); var truncated = false
            for ((i, cmd) in commands.withIndex()) {
                val r = shell(out, input, i + 1, cmd, maxData)
                if (r is Shell.Failed) return AdbResult.ProtocolError(r.reason)
                r as Shell.Done
                outputs += r.text; truncated = truncated || r.truncated
            }
            return AdbResult.Output(outputs, truncated)
        } catch (e: IOException) {
            return AdbResult.ProtocolError(e.message ?: e::class.java.simpleName)
        } finally { runCatching { socket.close() } }
    }

    private sealed interface Shell { class Done(val text: String, val truncated: Boolean) : Shell; class Failed(val reason: String) : Shell }

    private fun shell(out: java.io.OutputStream, input: java.io.InputStream, localId: Int, command: String, @Suppress("UNUSED_PARAMETER") maxData: Int): Shell {
        AdbMessage.write(out, AdbMessage(AdbMessage.A_OPEN, localId, 0, "shell:$command\u0000".toByteArray()))
        var remoteId = 0
        val buf = ByteArrayOutputStream(); var truncated = false
        while (true) {
            val m = try { AdbMessage.read(input) } catch (e: SocketTimeoutException) { return Shell.Failed("TV berhenti menjawab saat menjalankan perintah") } catch (e: EOFException) { break }
            when (m.command) {
                AdbMessage.A_OKAY -> remoteId = m.arg0
                AdbMessage.A_WRTE -> {
                    val room = maxBytes - buf.size()
                    if (room > 0) buf.write(m.data, 0, minOf(room, m.data.size)); if (m.data.size > room) truncated = true
                    AdbMessage.write(out, AdbMessage(AdbMessage.A_OKAY, localId, m.arg0))
                    if (m.arg0 != 0) remoteId = m.arg0
                }
                AdbMessage.A_CLSE -> { runCatching { AdbMessage.write(out, AdbMessage(AdbMessage.A_CLSE, localId, remoteId)) }; return Shell.Done(buf.toString(Charsets.UTF_8), truncated) }
                else -> return Shell.Failed("pesan tak terduga saat shell: $m")
            }
        }
        return Shell.Done(buf.toString(Charsets.UTF_8), truncated)
    }
}
