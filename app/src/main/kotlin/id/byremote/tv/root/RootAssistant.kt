package id.byremote.tv.root

/** Hasil satu langkah asisten root: [ok] bila langkahnya sukses, [lines] ringkasan yang tampil di layar (rincian lengkap ada di log). */
data class RootResult(val ok: Boolean, val lines: List<String>)

/**
 * Asisten root (percobaan) untuk HP yang profil HID Device-nya dimatikan pabrikan: mendiagnosis, mencoba mengaktifkan komponen layanannya, dan
 * mengembalikannya. Implementasi nyata HANYA ada di build debug (`src/debug`); build rilis memakai pengganti kosong, jadi rilis tidak memuat kode
 * eksekusi proses sama sekali (docs/security-posture.md).
 */
interface RootAssistant {
    /** true hanya di build debug. */
    val supported: Boolean
    suspend fun check(): RootResult
    suspend fun diagnose(): RootResult
    /** `pm enable` komponen HidDeviceService, memulai ulang Bluetooth, lalu menunggu; pemanggil mengecek ulang dukungan HID setelahnya. */
    suspend fun enableHidDevice(): RootResult
    suspend fun restoreHidDevice(): RootResult
}

/** Bagian murni (tanpa proses): daftar paket Bluetooth yang diizinkan dan nama komponen. Semua perintah root disusun dari sini, bukan dari teks bebas. */
object RootCommands {
    const val HID_DEVICE_SERVICE = "com.android.bluetooth.hid.HidDeviceService"
    private val PACKAGE_LINE = Regex("^package:(com\\.(?:android|google\\.android)\\.(?:bluetooth|btservices))\\s*$")
    private val PACKAGE_NAME = Regex("^com\\.(?:android|google\\.android)\\.(?:bluetooth|btservices)$")

    /** Paket Bluetooth dari keluaran `pm list packages`; baris lain (paket aplikasi lain, derau) diabaikan. */
    fun bluetoothPackages(pmListOutput: String): List<String> =
        pmListOutput.lineSequence().mapNotNull { PACKAGE_LINE.matchEntire(it.trim())?.groupValues?.get(1) }.distinct().toList()

    /** `paket/komponen` untuk `pm enable`/`pm default-state`; null bila nama paket di luar daftar izin. */
    fun hidDeviceComponent(pkg: String): String? = if (PACKAGE_NAME.matches(pkg)) "$pkg/$HID_DEVICE_SERVICE" else null

    /** `pm enable` berhasil bila keluarannya menyebut komponen berstatus enabled; galat ("Unknown component", "Error") dikenali. */
    fun enableSucceeded(output: String): Boolean = output.contains("new state: enabled", ignoreCase = true) && !output.contains("Error", ignoreCase = true)

    /** Disaring di shell: daftar penuh berisi ratusan paket, melebihi batas baris keluaran sehingga paket Bluetooth terlewat. */
    const val LIST_BT_PACKAGES = "pm list packages | grep -iE 'bluetooth|btservices'"

    fun isRoot(idOutput: String): Boolean = Regex("uid=0\\b").containsMatchIn(idOutput)
}
