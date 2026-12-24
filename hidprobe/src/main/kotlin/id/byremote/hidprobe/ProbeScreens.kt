package id.byremote.hidprobe

import android.bluetooth.BluetoothAdapter
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.byremote.tv.controller.ui.Layout
import id.byremote.tv.controller.ui.Spacing
import kotlinx.coroutines.delay

private val TABS = listOf("Input", "BLE", "Klasik", "Log")
private const val TAB_BLE = 1
private const val TAB_CLASSIC = 2
private const val TAB_LOG = 3

@Composable
internal fun ProbeApp(vm: ProbeViewModel, onCapture: () -> Unit, onShare: () -> Unit, onSave: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = Layout.CONTENT_MAX_DP.dp).fillMaxSize().padding(horizontal = Spacing.L.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                Header(vm)
                SegmentedTabs(TABS, tab) { tab = it }
                when (tab) {
                    0 -> InputTab(vm, onCapture) { tab = it }
                    TAB_BLE -> BleTab(vm)
                    TAB_CLASSIC -> ClassicTab(vm)
                    else -> LogTab(vm, onShare, onSave)
                }
            }
        }
    }
}

/** Kepala di semua tab: nama, status sambungan, umur event terakhir, dan peringatan bila Probe tidak di depan (event tidak direkam). */
@Composable
private fun Header(vm: ProbeViewModel) {
    val devices by vm.devices.collectAsState()
    val focused by vm.focused.collectAsState()
    val last by vm.lastEventMs.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(500); now = System.currentTimeMillis() } }
    val pads = devices.filter { it.bluetooth }
    Column(Modifier.padding(top = Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
        Text("Byremote HID Probe", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Led(if (pads.isEmpty()) LocalStatusColors.current.warning else LocalStatusColors.current.led)
            Text("${if (pads.isEmpty()) "Belum tersambung" else "Tersambung"} · ${eventAgeText(last, now)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!focused) Text("Probe tidak di depan: event tidak direkam",
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.error).padding(horizontal = Spacing.M.dp, vertical = Spacing.S.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onError)
    }
}

/** Isi tab yang bergulir utuh, supaya pada layar pendek atau font besar tidak ada kontrol yang tergencet. */
@Composable
private fun TabList(content: LazyListScope.() -> Unit) =
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp), contentPadding = PaddingValues(bottom = Spacing.XL.dp), content = content)

private fun openBluetoothSettings(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InputTab(vm: ProbeViewModel, onCapture: () -> Unit, onTab: (Int) -> Unit) {
    val devices by vm.devices.collectAsState(); val events by vm.inputEvents.collectAsState(); val seen by vm.coverage.collectAsState()
    val captured by vm.pointerCaptured.collectAsState(); val bonded by vm.bonded.collectAsState()
    val ctx = LocalContext.current
    val pads = devices.filter { it.bluetooth }
    TabList {
        item {
            ProbeCard {
                SectionTitle(when {
                    pads.isNotEmpty() -> "Perangkat input tersambung"
                    bonded.isNotEmpty() -> "Terpasang, belum jadi perangkat input"
                    else -> "Belum ada perangkat input Bluetooth"
                })
                Text(when {
                    pads.isNotEmpty() -> "${pads.joinToString { it.name }}. Berikutnya: tekan tombol dan gerakkan mouse di HP Byremote, lalu cek daftar uji di bawah."
                    bonded.isNotEmpty() -> "Berikutnya: di Pengaturan Bluetooth, ketuk HP Byremote dan nyalakan profil Perangkat input."
                    else -> "Berikutnya: pasangkan HP Byremote lewat tab Klasik atau BLE."
                }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    val captureText = if (captured) "Lepas pointer" else "Tangkap pointer (delta relatif)"
                    when {
                        pads.isNotEmpty() -> { ProbeButton(captureText, onCapture, tone = Tone.PRIMARY); ProbeButton("Buka log", { onTab(TAB_LOG) }) }
                        bonded.isNotEmpty() -> { ProbeButton("Pengaturan Bluetooth", { openBluetoothSettings(ctx) }, tone = Tone.PRIMARY); ProbeButton(captureText, onCapture) }
                        else -> {
                            ProbeButton("Cari (Klasik)", { onTab(TAB_CLASSIC) }, tone = Tone.PRIMARY)
                            ProbeButton("Pindai (BLE)", { onTab(TAB_BLE) })
                            ProbeButton(captureText, onCapture)
                        }
                    }
                }
            }
        }
        if (pads.isEmpty()) item {
            GuideCard("Belum muncul?", "Belum ada perangkat input dari Bluetooth (perangkat bawaan HP tidak dihitung). Untuk LE: pasangkan dulu, lalu di Pengaturan Bluetooth sistem ketuk HP Byremote dan nyalakan profil Perangkat input; tombol UUID sistem di tab BLE meminta sistem mengenali layanan HID-nya.")
        }
        if (pads.isEmpty()) item { GuideCard("Cara uji", "Pasangkan HP Byremote ke HP ini (tab Klasik atau BLE). Setelah terpasang, Android menganggapnya perangkat input dan tiap tombol atau gerakan muncul di sini.") }
        item {
            ProbeCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    SectionTitle("Daftar uji (${seen.size}/${Feature.entries.size} terlihat)", Modifier.weight(1f))
                    ProbeButton("Kosongkan", { vm.resetCoverage() })
                }
                LinearProgressIndicator({ seen.size.toFloat() / Feature.entries.size }, Modifier.fillMaxWidth(), color = LocalStatusColors.current.led,
                    trackColor = MaterialTheme.colorScheme.background, drawStopIndicator = {})
                Feature.entries.groupBy { it.group }.forEach { (group, list) ->
                    Text(group, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.XS.dp + 2.dp), verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp + 2.dp)) {
                        list.forEach { f -> Badge("${if (f in seen) "✓" else "○"} ${f.label}", strong = f in seen) }
                    }
                }
            }
        }
        if (pads.isNotEmpty()) item { GuideCard("Cara uji", "Pasangkan HP Byremote ke HP ini (tab Klasik atau BLE). Setelah terpasang, Android menganggapnya perangkat input dan tiap tombol atau gerakan muncul di sini.") }
        item { SectionTitle("Perangkat input (${pads.size} Bluetooth dari ${devices.size})", Modifier.padding(top = Spacing.S.dp)) }
        items(devices) { d ->
            ProbeCard {
                Text("${if (d.bluetooth) "● " else "○ "}${d.name}  [id ${d.id}]", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Mono("VID:PID %04X:%04X  sumber ${d.sources}  ${d.origin.label}${if (d.virtual) "  (virtual)" else ""}".format(d.vendor, d.product))
            }
        }
        item {
            Row(Modifier.padding(top = Spacing.S.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Event terbaru (${events.size})", Modifier.weight(1f))
                ProbeButton("Bersihkan", { vm.clearEvents() }, onBackground = true)
            }
        }
        if (events.isEmpty()) item { Text("Belum ada event dari perangkat input.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(events) { Mono(it, color = MaterialTheme.colorScheme.onBackground) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BleTab(vm: ProbeViewModel) {
    val ble = vm.ble
    val inputDevices by vm.devices.collectAsState()
    val found by ble.found.collectAsState(); val scanning by ble.scanning.collectAsState(); val report by ble.report.collectAsState(); val inspecting by ble.inspecting.collectAsState()
    var hidOnly by rememberSaveable { mutableStateOf(false) }
    var tryHid by rememberSaveable { mutableStateOf(true) } // bawaan aktif: baca karakteristik HID bila Android mengizinkan; perangkat HID ditandai ●
    // Alamat BLE yang belum dipasangkan berganti-ganti (alamat acak): entri yang sudah lama tidak terlihat dibuang supaya tidak dipilih yang sudah tidak berlaku.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val visible = found.filter { now - it.lastSeenMs < 20_000 }
    val ctx = LocalContext.current
    val bonded by vm.bonded.collectAsState()
    val pads = inputDevices.filter { it.bluetooth }
    var pendingInspect by remember { mutableStateOf<Pair<String, String>?>(null) }
    pendingInspect?.let { (addr, warn) ->
        AlertDialog(
            onDismissRequest = { pendingInspect = null }, title = { Text("Inspeksi perangkat tersambung") }, text = { Text(warn) },
            confirmButton = { TextButton({ pendingInspect = null; vm.inspect(addr, tryHid) }) { Text("Lanjutkan") } },
            dismissButton = { TextButton({ pendingInspect = null }) { Text("Batal") } },
        )
    }
    TabList {
        item {
            ProbeCard {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    ProbeButton(if (scanning) "Memindai…" else "Pindai", { ble.startScan(hidOnly) }, tone = Tone.PRIMARY, enabled = !scanning)
                    ProbeButton("Henti", { ble.stopScan() }, enabled = scanning)
                    if (inspecting != null) ProbeButton("Putus", { ble.close() }, tone = Tone.DANGER)
                    ProbeButton("Pengaturan Bluetooth", { openBluetoothSettings(ctx) })
                }
                SwitchRow("Hanya yang mengiklankan HID (0x1812); matikan bila hasil kosong", hidOnly) { hidOnly = it }
                Text("Perangkat input dari Bluetooth: ${if (pads.isEmpty()) "BELUM ADA" else pads.joinToString { it.name }}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        item {
            GuideCard("Cara uji LE", "Di HP Byremote: pilih transport Bluetooth LE dan mulai pemasangan (iklan menyala). Di sini pindai, pasangkan, lalu Inspeksi untuk melihat pohon GATT. Isi HID (Report Map, report) tidak bisa dibaca aplikasi biasa; buktinya ada di tab Input setelah HP ini menyambung ke perangkat itu lewat Pengaturan Bluetooth (profil Perangkat input).")
        }
        item {
            Column(Modifier.padding(top = Spacing.S.dp)) {
                SectionTitle("Ditemukan (${visible.size})")
                Text("Alamat yang tidak terlihat 20 dtk dibuang. Pasangkan segera setelah muncul.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(visible) { f ->
            ProbeCard {
                Text("${if (f.hid) "● HID " else "○ "}${f.name ?: "(tanpa nama)"}  ${f.rssi} dBm", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Mono("${f.address}  terlihat ${(now - f.lastSeenMs) / 1000} dtk lalu  ${f.services.joinToString().ifEmpty { "tanpa daftar layanan" }}")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    ProbeButton("Pasangkan", { ble.bond(f.address) }, tone = Tone.PRIMARY)
                    ProbeButton("Inspeksi", { val w = vm.inspectWarningFor(f.address); if (w == null) vm.inspect(f.address, tryHid) else pendingInspect = f.address to w })
                    ProbeButton("UUID sistem", { vm.classic.refreshUuids(f.address) })
                }
            }
        }
        item {
            ProbeCard {
                Text("Sudah terpasang di HP ini: ${bonded.joinToString().ifEmpty { "tidak ada" }}. Bila HP pengirim tidak muncul di pindai, Lupakan pemasangan lamanya di Pengaturan Bluetooth (di kedua HP) lalu pindai lagi.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SwitchRow("Coba baca karakteristik HID (Android biasanya tidak menjawab; itu perilaku Android, bukan cacat pengirim)", tryHid) { tryHid = it }
            }
        }
        item { SectionTitle("Hasil inspeksi", Modifier.padding(top = Spacing.S.dp)) }
        if (report.isEmpty()) item { Text("Belum ada. Tekan Inspeksi pada perangkat yang ditemukan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(report) { Mono(it, color = if (LogFilter.isProblem(it)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassicTab(vm: ProbeViewModel) {
    val c = vm.classic; val ctx = LocalContext.current
    val items by c.items.collectAsState(); val discovering by c.discovering.collectAsState()
    TabList {
        item {
            ProbeCard {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    ProbeButton(if (discovering) "Mencari…" else "Cari", { c.start() }, tone = Tone.PRIMARY, enabled = !discovering)
                    ProbeButton("Henti", { c.stop() }, enabled = discovering)
                    ProbeButton("Terlihat", { ctx.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)) })
                    ProbeButton("Pengaturan Bluetooth", { openBluetoothSettings(ctx) })
                }
            }
        }
        item { GuideCard("Cara uji klasik", "Di HP Byremote: jenis Remote/Keyboard, transport Klasik, mulai pemasangan lalu \"Jadikan HP terlihat\". Di sini cari dan pasangkan. UUID 0x1124 berarti perangkat mengiklankan HID.") }
        if (items.isEmpty()) item { Text("Belum ada perangkat. Tekan Cari.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(items) { d ->
            ProbeCard {
                Text("${if (d.hid == true) "● HID " else "○ "}${d.name ?: "(tanpa nama)"}  [${d.type}, bond ${d.bond}]", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Mono("${d.address}  HID 0x1124: ${when (d.hid) { true -> "ADA"; false -> "tidak ada"; null -> "belum diketahui" }}")
                if (d.uuids.isNotEmpty()) Mono(d.uuids.joinToString())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    ProbeButton("Pasangkan", { c.bond(d.address) }, tone = Tone.PRIMARY)
                    ProbeButton("Periksa UUID", { c.refreshUuids(d.address) })
                    ProbeButton("Sambung (host)", { c.connectHost(d.address) })
                }
            }
        }
    }
}

/** Teks log bisa sangat besar: batas transaksi clipboard (±1 MB) membuat salinan gagal diam-diam. Dipotong ke bagian terbaru bila perlu dan hasilnya dilaporkan. */
private fun copyLog(ctx: Context, vm: ProbeViewModel) {
    val full = vm.fullReport()
    val limit = 400_000
    val text = if (full.length > limit) "(log dipotong: ${full.length - limit} karakter tertua dibuang; pakai Simpan untuk berkas lengkap)\n" + full.takeLast(limit) else full
    val msg = try {
        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("hidprobe", text)); "Log disalin (${text.length} karakter). Tempel di chat."
    } catch (e: Exception) { "Gagal menyalin (${e.javaClass.simpleName}). Pakai Simpan atau Bagikan." }
    android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
    vm.addLog("Salin: $msg")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogTab(vm: ProbeViewModel, onShare: () -> Unit, onSave: () -> Unit) {
    val ctx = LocalContext.current
    var lines by remember { mutableStateOf(emptyList<String>()) }
    var fileKb by remember { mutableLongStateOf(0L) }
    val allMotion by vm.logAllMotion.collectAsState()
    var filter by rememberSaveable { mutableStateOf(LogFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false }, title = { Text("Hapus log?") },
            text = { Text("Seluruh log di memori dan berkas akan dihapus. Salin atau Simpan dulu bila masih diperlukan.") },
            confirmButton = { TextButton({ confirmClear = false; vm.clearLog() }) { Text("Hapus") } },
            dismissButton = { TextButton({ confirmClear = false }) { Text("Batal") } },
        )
    }
    // Log hidup: disegarkan berkala selama tab terlihat (tiap event Bluetooth/gerak menambah baris, jadi tidak disalin per baris).
    LaunchedEffect(Unit) { while (true) { lines = vm.store.snapshot(); fileKb = vm.logFile.sizeBytes() / 1024; delay(500) } }
    val shown = remember(lines, filter, query) { if (filter == LogFilter.ALL && query.isBlank()) lines else lines.filter { LogFilter.matches(it, filter, query) } }
    val filtered = filter != LogFilter.ALL || query.isNotBlank()
    // Dapat dipilih: baris bisa ditekan lama lalu disalin bila Salin penuh tidak diinginkan.
    SelectionContainer {
        TabList {
            item {
                DisableSelection {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                        ProbeCard {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                                ProbeButton("Salin", { copyLog(ctx, vm) }, tone = Tone.PRIMARY)
                                ProbeButton("Bagikan", onShare)
                                ProbeButton("Simpan", onSave)
                                ProbeButton("Tandai", { vm.mark() })
                                ProbeButton("Bersihkan", { confirmClear = true }, tone = Tone.DANGER)
                            }
                            SwitchRow("Catat setiap event gerak (tanpa batas 100 ms)", allMotion) { vm.logAllMotion.value = it }
                        }
                        OutlinedTextField(
                            value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                            placeholder = { Text("Cari di log") },
                            trailingIcon = if (query.isNotEmpty()) { { TextButton({ query = "" }) { Text("Hapus") } } } else null,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                            LogFilter.entries.forEach { f ->
                                FilterChip(selected = f == filter, onClick = { filter = f }, label = { Text(f.label) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
                            }
                        }
                        Text("${lines.size} baris di memori, berkas $fileKb KB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (filtered) Text("Tampil ${shown.size} baris. Salin, Simpan, dan Bagikan tetap memuat seluruh log.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (shown.isEmpty()) item { Text(if (filtered) "Tidak ada baris yang cocok." else "Log kosong.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(shown) { line ->
                val color = when {
                    LogFilter.isProblem(line) -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onBackground
                }
                Text(line, Modifier.fillMaxWidth(), color = color, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = MaterialTheme.typography.bodySmall.fontSize, lineHeight = MaterialTheme.typography.bodySmall.lineHeight,
                    fontWeight = if (LogFilter.isMark(line)) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
