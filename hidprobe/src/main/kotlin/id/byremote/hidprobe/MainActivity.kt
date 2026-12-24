package id.byremote.hidprobe

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
        val wanted = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        permissions.launch(wanted)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { ProbeApp(vm, onCapture = ::togglePointerCapture, onShare = ::shareLog, onSave = { saveDoc.launch("hidprobe-log-${System.currentTimeMillis()}.txt") }) }
            }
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

private val TABS = listOf("Input", "BLE", "Klasik", "Log")

@Composable
private fun ProbeApp(vm: ProbeViewModel, onCapture: () -> Unit, onShare: () -> Unit, onSave: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Byremote HID Probe", style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TABS.forEachIndexed { i, name ->
                if (i == tab) Button({ tab = i }, Modifier.weight(1f)) { Text(name) } else OutlinedButton({ tab = i }, Modifier.weight(1f)) { Text(name) }
            }
        }
        StatusBand(vm)
        when (tab) {
            0 -> InputTab(vm, onCapture)
            1 -> BleTab(vm)
            2 -> ClassicTab(vm)
            else -> LogTab(vm, onShare, onSave)
        }
    }
}

/** Pita status: Probe harus di depan agar Android mengirim event input; menampilkan umur event terakhir. */
@Composable
private fun StatusBand(vm: ProbeViewModel) {
    val focused by vm.focused.collectAsState(); val last by vm.lastEventMs.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(500); now = System.currentTimeMillis() } }
    if (!focused) Text("Probe tidak di depan: event tidak direkam", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
    Text(eventAgeText(last, now), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Mono(text: String) = Text(text, fontFamily = FontFamily.Monospace, fontSize = 12.sp)

@Composable
private fun InputTab(vm: ProbeViewModel, onCapture: () -> Unit) {
    val devices by vm.devices.collectAsState(); val events by vm.inputEvents.collectAsState(); val seen by vm.coverage.collectAsState(); val captured by vm.pointerCaptured.collectAsState()
    Text("Pasangkan HP Byremote ke HP ini (tab Klasik atau BLE). Setelah terpasang, Android menganggapnya perangkat input dan tiap tombol atau gerakan muncul di sini.", style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(onCapture) { Text(if (captured) "Lepas pointer" else "Tangkap pointer (delta relatif)") }
    if (devices.none { it.bluetooth }) Text("Belum ada perangkat input dari Bluetooth (perangkat bawaan HP tidak dihitung). Untuk LE: pasangkan dulu, lalu di Pengaturan Bluetooth sistem ketuk HP Byremote dan nyalakan profil Perangkat input; tombol UUID sistem di tab BLE meminta sistem mengenali layanan HID-nya.", style = MaterialTheme.typography.bodyMedium)
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { Text("Perangkat input (${devices.count { it.bluetooth }} Bluetooth dari ${devices.size})", style = MaterialTheme.typography.titleMedium) }
        items(devices) { d ->
            Text("${if (d.bluetooth) "● " else "○ "}${d.name}  [id ${d.id}]", style = MaterialTheme.typography.bodyMedium)
            Mono("  VID:PID %04X:%04X  sumber ${d.sources}  ${d.origin.label}${if (d.virtual) "  (virtual)" else ""}".format(d.vendor, d.product))
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daftar uji (${seen.size}/${Feature.entries.size} terlihat)", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                OutlinedButton({ vm.resetCoverage() }) { Text("Kosongkan") }
            }
        }
        Feature.entries.groupBy { it.group }.forEach { (group, list) ->
            item { Text(group, style = MaterialTheme.typography.labelLarge) }
            items(list) { f -> Text("${if (f in seen) "✓" else "○"} ${f.label}", style = MaterialTheme.typography.bodyMedium) }
        }
        item { HorizontalDivider(Modifier.padding(vertical = 6.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Text("Event terbaru (${events.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); OutlinedButton({ vm.clearEvents() }) { Text("Bersihkan") } } }
        items(events) { Mono(it) }
    }
}

@Composable
private fun BleTab(vm: ProbeViewModel) {
    val ble = vm.ble
    val inputDevices by vm.devices.collectAsState()
    val found by ble.found.collectAsState(); val scanning by ble.scanning.collectAsState(); val report by ble.report.collectAsState(); val inspecting by ble.inspecting.collectAsState()
    var hidOnly by rememberSaveable { mutableStateOf(false) }
    var tryHid by rememberSaveable { mutableStateOf(true) } // bawaan aktif: baca karakteristik HID bila Android mengizinkan; perangkat HID ditandai ●
    // Alamat BLE yang belum dipasangkan berganti-ganti (alamat acak): entri yang sudah lama tidak terlihat dibuang supaya tidak dipilih yang sudah tidak berlaku.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val visible = found.filter { now - it.lastSeenMs < 20_000 }
    Text("Di HP Byremote: pilih transport Bluetooth LE dan mulai pemasangan (iklan menyala). Di sini pindai, pasangkan, lalu Inspeksi untuk melihat pohon GATT. Isi HID (Report Map, report) tidak bisa dibaca aplikasi biasa; buktinya ada di tab Input setelah HP ini menyambung ke perangkat itu lewat Pengaturan Bluetooth (profil Perangkat input).", style = MaterialTheme.typography.bodyMedium)
    Row(verticalAlignment = Alignment.CenterVertically) { Switch(hidOnly, { hidOnly = it }); Text("  Hanya yang mengiklankan HID (0x1812); matikan bila hasil kosong") }
    val ctx = LocalContext.current
    val bonded by vm.bonded.collectAsState()
    val pads = inputDevices.filter { it.bluetooth }
    var pendingInspect by remember { mutableStateOf<Pair<String, String>?>(null) }
    pendingInspect?.let { (addr, warn) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingInspect = null }, title = { Text("Inspeksi perangkat tersambung") }, text = { Text(warn) },
            confirmButton = { Button({ pendingInspect = null; vm.inspect(addr, tryHid) }) { Text("Lanjutkan") } },
            dismissButton = { OutlinedButton({ pendingInspect = null }) { Text("Batal") } },
        )
    }
    Text("Perangkat input dari Bluetooth: ${if (pads.isEmpty()) "BELUM ADA" else pads.joinToString { it.name }}", style = MaterialTheme.typography.titleMedium)
    Text("Sudah terpasang di HP ini: ${bonded.joinToString().ifEmpty { "tidak ada" }}. Bila HP pengirim tidak muncul di pindai, Lupakan pemasangan lamanya di Pengaturan Bluetooth (di kedua HP) lalu pindai lagi.", style = MaterialTheme.typography.bodySmall)
    OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) { Text("Pengaturan Bluetooth") }
    Row(verticalAlignment = Alignment.CenterVertically) { Switch(tryHid, { tryHid = it }); Text("  Coba baca karakteristik HID (Android biasanya tidak menjawab; itu perilaku Android, bukan cacat pengirim)") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ ble.startScan(hidOnly) }, enabled = !scanning) { Text(if (scanning) "Memindai…" else "Pindai") }
        OutlinedButton({ ble.stopScan() }, enabled = scanning) { Text("Henti") }
        if (inspecting != null) OutlinedButton({ ble.close() }) { Text("Putus") }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { Text("Ditemukan (${visible.size}); alamat yang tidak terlihat 20 dtk dibuang. Pasangkan segera setelah muncul.", style = MaterialTheme.typography.titleMedium) }
        items(visible) { f ->
            Text("${if (f.hid) "● HID " else "○ "}${f.name ?: "(tanpa nama)"}  ${f.rssi} dBm", style = MaterialTheme.typography.bodyMedium)
            Mono("  ${f.address}  terlihat ${(now - f.lastSeenMs) / 1000} dtk lalu  ${f.services.joinToString().ifEmpty { "tanpa daftar layanan" }}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ ble.bond(f.address) }) { Text("Pasangkan") }
                OutlinedButton({ vm.classic.refreshUuids(f.address) }) { Text("UUID sistem") }
                Button({ val w = vm.inspectWarningFor(f.address); if (w == null) vm.inspect(f.address, tryHid) else pendingInspect = f.address to w }) { Text("Inspeksi") }
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = 6.dp)); Text("Hasil inspeksi", style = MaterialTheme.typography.titleMedium) }
        items(report) { Mono(it) }
    }
}

@Composable
private fun ClassicTab(vm: ProbeViewModel) {
    val c = vm.classic; val ctx = LocalContext.current
    val items by c.items.collectAsState(); val discovering by c.discovering.collectAsState()
    Text("Di HP Byremote: jenis Remote/Keyboard, transport Klasik, mulai pemasangan lalu \"Jadikan HP terlihat\". Di sini cari dan pasangkan. UUID 0x1124 berarti perangkat mengiklankan HID.", style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ c.start() }, enabled = !discovering) { Text(if (discovering) "Mencari…" else "Cari") }
        OutlinedButton({ c.stop() }, enabled = discovering) { Text("Henti") }
        OutlinedButton({ ctx.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)) }) { Text("Terlihat") }
    }
    OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) { Text("Pengaturan Bluetooth") }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(items) { d ->
            Text("${if (d.hid == true) "● HID " else "○ "}${d.name ?: "(tanpa nama)"}  [${d.type}, bond ${d.bond}]", style = MaterialTheme.typography.bodyMedium)
            Mono("  ${d.address}  HID 0x1124: ${when (d.hid) { true -> "ADA"; false -> "tidak ada"; null -> "belum diketahui" }}")
            if (d.uuids.isNotEmpty()) Mono("  " + d.uuids.joinToString())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ c.bond(d.address) }) { Text("Pasangkan") }
                OutlinedButton({ c.refreshUuids(d.address) }) { Text("Periksa UUID") }
                OutlinedButton({ c.connectHost(d.address) }) { Text("Sambung (host)") }
            }
        }
    }
}

@Composable
private fun LogTab(vm: ProbeViewModel, onShare: () -> Unit, onSave: () -> Unit) {
    val ctx = LocalContext.current
    var lines by remember { mutableStateOf(emptyList<String>()) }
    var fileKb by remember { mutableStateOf(0L) }
    val allMotion by vm.logAllMotion.collectAsState()
    // Log hidup: disegarkan berkala selama tab terlihat (tiap event Bluetooth/gerak menambah baris, jadi tidak disalin per baris).
    LaunchedEffect(Unit) { while (true) { lines = vm.store.snapshot(); fileKb = vm.logFile.sizeBytes() / 1024; delay(500) } }
    Text("${lines.size} baris di memori, berkas ${fileKb} KB", style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({
            // Teks log bisa sangat besar: batas transaksi clipboard (±1 MB) membuat salinan gagal diam-diam. Dipotong ke bagian terbaru bila perlu dan hasilnya dilaporkan.
            val full = vm.fullReport()
            val limit = 400_000
            val text = if (full.length > limit) "(log dipotong: ${full.length - limit} karakter tertua dibuang; pakai Simpan untuk berkas lengkap)\n" + full.takeLast(limit) else full
            val msg = try {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("hidprobe", text)); "Log disalin (${text.length} karakter). Tempel di chat."
            } catch (e: Exception) { "Gagal menyalin (${e.javaClass.simpleName}). Pakai Simpan atau Bagikan." }
            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
            vm.addLog("Salin: $msg")
        }) { Text("Salin") }
        Button(onSave) { Text("Simpan") }
        Button(onShare) { Text("Bagikan") }
        OutlinedButton({ vm.mark() }) { Text("Tandai") }
        OutlinedButton({ vm.clearLog() }) { Text("Bersihkan") }
    }
    Row(verticalAlignment = Alignment.CenterVertically) { Switch(allMotion, { vm.logAllMotion.value = it }); Text("  Catat setiap event gerak (tanpa batas 100 ms)") }
    // Dapat dipilih: baris bisa ditekan lama lalu disalin satu per satu bila Salin penuh tidak diinginkan.
    androidx.compose.foundation.text.selection.SelectionContainer { LazyColumn(Modifier.fillMaxSize()) { items(lines) { Mono(it) } } }
}
