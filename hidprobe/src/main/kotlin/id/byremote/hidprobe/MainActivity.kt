package id.byremote.hidprobe

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels

/**
 * Aplikasi uji kedua (pasangan Byremote): dipasang di HP KEDUA dan berperan sebagai "TV palsu".
 * HP pertama menjalankan Byremote (jenis Remote/Keyboard/Kombo/Gamepad, transport Klasik atau LE); HP ini memasangkan, lalu menampilkan
 * apa yang sebenarnya diterima: perangkat input yang muncul di sistem, tiap tombol/gerakan, serta layanan GATT yang diiklankan.
 */
class MainActivity : ComponentActivity() {
    private val vm: ProbeViewModel by viewModels()
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.addLog("Izin: $it"); vm.logEnvironment() }

    /** Simpan log ke berkas pilihan pengguna (Unduhan, Drive, dll.) lewat pemilih sistem: tanpa izin penyimpanan. */
    private val saveDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) { vm.addLog("Simpan: dibatalkan"); return@registerForActivityResult }
        try {
            val text = vm.logFile.readAll().ifEmpty { vm.store.text() }
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } ?: error("tidak bisa membuka tujuan")
            vm.addLog("Simpan: ${text.length} karakter ditulis ke $uri")
        } catch (e: Exception) { vm.addLog("Simpan: GAGAL ${e.javaClass.simpleName}: ${e.message}") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // ikon bilah status/navigasi mengikuti terang/gelap sistem; inset diurus ProbeApp
        val wanted = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        permissions.launch(wanted)
        setContent {
            ProbeTheme { ProbeApp(vm, onCapture = ::togglePointerCapture, onShare = ::shareLog, onSave = { saveDoc.launch("hidprobe-log-${System.currentTimeMillis()}.txt") }) }
        }
    }

    /** Membagikan berkas log lengkap (bukan hanya yang tampil di layar) lewat FileProvider. */
    private fun shareLog() {
        val f = vm.logFile.file
        if (!f.exists()) { vm.addLog("Bagikan: berkas log belum ada"); return }
        // Berkas gabungan: setelah rotasi, berkas aktif saja hanya memuat baris terbaru.
        val shared = java.io.File(f.parentFile, "hidprobe-share.txt")
        try { shared.writeText(vm.logFile.readAll()) } catch (e: java.io.IOException) { vm.addLog("Bagikan: GAGAL ${e.javaClass.simpleName}"); return }
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.logs", shared)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Bagikan log HID Probe"))
    }

    // Semua event dari perangkat input (keyboard, D-pad, gamepad, mouse) dicatat sebelum diteruskan ke tampilan.
    @android.annotation.SuppressLint("RestrictedApi") // dispatchKeyEvent milik androidx.core diberi batas, padahal ini override Activity biasa yang memang sah
    override fun dispatchKeyEvent(event: KeyEvent): Boolean { vm.onKey(event); return super.dispatchKeyEvent(event) }
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean { vm.onMotion(event); return super.dispatchGenericMotionEvent(event) }
    // Klik dan seret mouse datang lewat jalur sentuh (ACTION_DOWN/MOVE dengan tombol); layar sentuh HP sendiri disaring di ViewModel.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean { vm.onTouch(event); return super.dispatchTouchEvent(event) }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); vm.onWindowFocus(hasFocus) }
    override fun onResume() { super.onResume(); vm.onLifecycle("onResume"); vm.refreshBonded() }
    override fun onPause() { vm.onLifecycle("onPause"); super.onPause() }

    override fun onPointerCaptureChanged(hasCapture: Boolean) { super.onPointerCaptureChanged(hasCapture); vm.pointerCaptured.value = hasCapture; vm.addLog("Pointer capture: ${if (hasCapture) "AKTIF (delta relatif)" else "mati"}") }

    /** Tangkap pointer: mouse jadi delta relatif (sumber mouse-relatif), diterima lewat listener tampilan karena tidak lewat dispatchGenericMotionEvent. */
    private fun togglePointerCapture() {
        val v = window.decorView
        if (vm.pointerCaptured.value) { v.releasePointerCapture(); return }
        v.setOnCapturedPointerListener { _, e -> vm.onMotion(e); true }
        v.requestFocus(); v.requestPointerCapture()
    }
}
