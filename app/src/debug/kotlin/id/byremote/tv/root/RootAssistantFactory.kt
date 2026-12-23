package id.byremote.tv.root

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Implementasi root (hanya build debug). Setiap perintah disusun dari daftar tetap di [RootCommands]; tidak ada teks bebas yang masuk ke shell.
 * Keluaran tiap perintah dicatat di log (`root_cmd` dan `root_out`) supaya diagnosis bisa dibaca dari log yang dibagikan.
 */
object RootAssistantFactory {
    fun create(log: DiagLog): RootAssistant = RootAssistantImpl(log)
}

private class RootAssistantImpl(private val log: DiagLog) : RootAssistant {
    override val supported = true
    private val SU_CANDIDATES = listOf("su", "/system/bin/su", "/system/xbin/su", "/sbin/su", "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su")

    /** Menjalankan satu perintah sebagai root dengan batas waktu; keluaran dibatasi supaya log tidak banjir. */
    private suspend fun su(label: String, command: String, timeoutMs: Long = 10_000, maxLines: Int = 60): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        val out = ArrayList<String>()
        var exit = -1
        // Beberapa pengelola root tidak menaruh `su` di PATH aplikasi: coba jalur lazim satu per satu dan catat alasan tiap kegagalan (kandidat; tidak semua ada di semua ROM).
        val errors = ArrayList<String>()
        var started: Process? = null
        var usedPath = ""
        for (path in SU_CANDIDATES) {
            try { started = ProcessBuilder(path, "-c", command).redirectErrorStream(true).start(); usedPath = path; break }
            catch (e: IOException) { errors += "$path: ${e.message.orEmpty().take(70)}" }
        }
        val p = started
        if (p == null) {
            out += "su tidak bisa dijalankan"
            log.log("root_cmd", mapOf("name" to label, "exit" to -2, "reason" to "su_unavailable", "errors" to errors.joinToString(" | ")), LogLevel.WARN)
            return@withContext -2 to out
        }
        try {
            // Aliran dikuras sampai habis (pipa penuh menahan proses). destroyForcibly() menutup aliran: IOException di thread ini tanpa runCatching = crash.
            val reader = Thread { runCatching { p.inputStream.bufferedReader().useLines { seq -> seq.forEach { synchronized(out) { if (out.size < maxLines) out += it } } } } }.apply { isDaemon = true; start() }
            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) { p.destroyForcibly(); synchronized(out) { out += "(waktu habis ${timeoutMs / 1000} dtk)" } } else exit = p.exitValue()
            reader.join(500)
        } catch (e: IOException) {
            out += "su gagal di tengah jalan"
            log.log("root_cmd", mapOf("name" to label, "exit" to -2, "reason" to "su_io_error", "path" to usedPath, "error" to e.message.orEmpty().take(80)), LogLevel.WARN)
            return@withContext -2 to out
        }
        val result = synchronized(out) { out.toList() } // pembaca bisa masih hidup setelah join
        log.log("root_cmd", mapOf("name" to label, "exit" to exit, "lines" to result.size))
        for (l in result) log.log("root_out", mapOf("name" to label, "line" to l.take(200)), LogLevel.DEBUG)
        exit to result
    }

    override suspend fun check(): RootResult {
        val (exit, lines) = su("id", "id", timeoutMs = 20_000) // izin root bisa menunggu jawaban pengguna di Magisk
        val ok = exit == 0 && RootCommands.isRoot(lines.joinToString(" "))
        return RootResult(ok, listOf(if (ok) "root: ADA (${lines.firstOrNull().orEmpty().take(60)})" else "root: TIDAK tersedia atau ditolak (exit=$exit). Beri izin root ke Byremote di pengelola root (Superuser) lalu ulangi"))
    }

    private suspend fun btPackages(): List<String> = RootCommands.bluetoothPackages(su("pm_list", RootCommands.LIST_BT_PACKAGES).second.joinToString("\n"))

    override suspend fun diagnose(): RootResult {
        val root = check()
        if (!root.ok) return root
        val lines = ArrayList(root.lines)
        val pkgs = btPackages()
        lines += "paket Bluetooth: ${pkgs.joinToString().ifEmpty { "tidak ditemukan" }}"
        for (pkg in pkgs) {
            val comp = RootCommands.hidDeviceComponent(pkg) ?: continue
            val dump = su("pm_dump_hid_$pkg", "pm dump $pkg | grep -iE 'HidDeviceService|HidHostService'", maxLines = 20)
            lines += "$pkg: komponen HID di manifest: ${if (dump.second.any { it.contains("HidDeviceService") }) "ADA" else "tidak terlihat"} ($comp)"
        }
        val overlays = su("overlay_list", "cmd overlay list 2>&1 | grep -iE 'bluetooth|btservices'").second
        lines += "overlay terkait Bluetooth: ${overlays.size} entri"
        val props = su("getprop_bt", "getprop | grep -iE 'bluetooth|bt\\.'", maxLines = 40).second
        lines += "properti Bluetooth: ${props.size} entri (lihat log: root_out)"
        su("dumpsys_bt", "dumpsys bluetooth_manager | grep -iE 'hid|profile'", maxLines = 60)
        su("logcat_hid", "logcat -d | grep -iE 'HidDevice|hid.*(enable|support|start)' | tail -40", maxLines = 40)
        lines += "rincian lengkap ada di log (peristiwa root_cmd dan root_out); bagikan log setelah diagnosis"
        return RootResult(true, lines)
    }

    private suspend fun restartBluetooth(lines: MutableList<String>) {
        su("bt_off", "svc bluetooth disable"); delay(3_000)
        su("bt_on", "svc bluetooth enable"); delay(5_000)
        lines += "Bluetooth dimatikan lalu dinyalakan ulang"
    }

    override suspend fun enableHidDevice(): RootResult {
        val root = check()
        if (!root.ok) return root
        val lines = ArrayList(root.lines)
        val pkgs = btPackages()
        if (pkgs.isEmpty()) return RootResult(false, lines + "paket Bluetooth tidak ditemukan; tidak ada yang diubah")
        var any = false
        for (pkg in pkgs) {
            val comp = RootCommands.hidDeviceComponent(pkg) ?: continue
            val (_, out) = su("pm_enable_$pkg", "pm enable $comp")
            val ok = RootCommands.enableSucceeded(out.joinToString(" "))
            lines += "pm enable $comp: ${if (ok) "BERHASIL" else out.firstOrNull().orEmpty().take(80).ifEmpty { "gagal" }}"
            any = any || ok
        }
        if (!any) return RootResult(false, lines + "tidak ada komponen yang bisa diaktifkan; profil dikendalikan konfigurasi lain (lihat modul overlay di docs/root-bt-hid.md)")
        restartBluetooth(lines)
        return RootResult(true, lines)
    }

    override suspend fun restoreHidDevice(): RootResult {
        val root = check()
        if (!root.ok) return root
        val lines = ArrayList(root.lines)
        for (pkg in btPackages()) {
            val comp = RootCommands.hidDeviceComponent(pkg) ?: continue
            val (_, out) = su("pm_default_$pkg", "pm default-state $comp")
            lines += "pm default-state $comp: ${out.firstOrNull().orEmpty().take(80)}"
        }
        restartBluetooth(lines)
        return RootResult(true, lines)
    }
}
