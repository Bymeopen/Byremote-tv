package id.byremote.tv.android

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.ui.BtDeviceItem
import id.byremote.tv.controller.ui.BtDeviceKind
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Hasil pemasangan (bonding) satu perangkat. */
enum class BondResult { BONDED, FAILED }

/**
 * Daftar, pencarian, dan pemasangan perangkat Bluetooth untuk memilih TV. Semua panggilan memakai izin runtime
 * BLUETOOTH_CONNECT (daftar, pasang) dan BLUETOOTH_SCAN dengan flag neverForLocation (cari, API 31+); tanpa izin hasilnya
 * kosong. Di API 30 ke bawah pencarian tidak ditawarkan (butuh izin lokasi): hanya perangkat yang sudah dipasangkan.
 */
class BtDevices(private val context: Context, private val log: DiagLog) {
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    private fun has(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Pencarian hanya di API 31+ dan bila izin BLUETOOTH_SCAN sudah diberikan. */
    fun canScan(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && has(Manifest.permission.BLUETOOTH_SCAN)
    fun scanSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    @SuppressLint("MissingPermission")
    fun bonded(): List<BtDeviceItem> = try {
        adapter?.bondedDevices.orEmpty().map { it.toItem(bonded = true) }
    } catch (e: SecurityException) {
        log.log("bt_list_denied"); emptyList()
    }

    /** Mengalirkan perangkat yang ditemukan sampai pencarian selesai atau flow dibatalkan; pencarian selalu dihentikan. */
    @SuppressLint("MissingPermission")
    fun scan(): Flow<BtDeviceItem> = callbackFlow {
        val bt = adapter
        if (bt == null || !canScan()) { close(); return@callbackFlow }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> deviceOf(intent)?.let { trySend(it.toItem(bonded = it.bondState == BluetoothDevice.BOND_BONDED)) }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> close()
                }
            }
        }
        val filter = IntentFilter().apply { addAction(BluetoothDevice.ACTION_FOUND); addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED) }
        // Proses Bluetooth bukan UID sistem: NOT_EXPORTED membuang siarannya (API 33+). Aksinya terproteksi, jadi aman diekspor.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        val started = try { bt.startDiscovery() } catch (e: SecurityException) { false }
        log.log("bt_scan_start", mapOf("started" to started))
        if (!started) close()
        awaitClose {
            try { bt.cancelDiscovery() } catch (_: SecurityException) { /* izin dicabut: tidak ada yang bisa dihentikan */ }
            context.unregisterReceiver(receiver)
            log.log("bt_scan_stop")
        }
    }

    /**
     * Memasangkan perangkat (dialog pairing sistem muncul) dan mengalirkan hasil akhirnya. Perangkat yang sudah dipasangkan
     * langsung BONDED.
     */
    @SuppressLint("MissingPermission")
    fun pair(address: String): Flow<BondResult> = callbackFlow {
        val bt = adapter
        val device = try { bt?.getRemoteDevice(address) } catch (e: IllegalArgumentException) { null }
        if (bt == null || device == null) { trySend(BondResult.FAILED); close(); return@callbackFlow }
        if (try { device.bondState == BluetoothDevice.BOND_BONDED } catch (e: SecurityException) { false }) { trySend(BondResult.BONDED); close(); return@callbackFlow }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val d = deviceOf(intent) ?: return
                if (!d.address.equals(address, ignoreCase = true)) return
                when (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)) {
                    BluetoothDevice.BOND_BONDED -> { trySend(BondResult.BONDED); close() }
                    BluetoothDevice.BOND_NONE -> { trySend(BondResult.FAILED); close() }
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED), ContextCompat.RECEIVER_EXPORTED)
        val started = try { device.createBond() } catch (e: SecurityException) { false }
        log.log("bt_bond_start", mapOf("started" to started))
        if (!started) { trySend(BondResult.FAILED); close() }
        awaitClose { context.unregisterReceiver(receiver) }
    }

    private fun remoteOrNull(address: String): BluetoothDevice? = try { adapter?.getRemoteDevice(address) } catch (e: IllegalArgumentException) { null }

    /** Nama perangkat untuk alamat itu (butuh BLUETOOTH_CONNECT); null bila izin tidak ada, alamat tidak valid, atau namanya tidak diketahui. */
    @SuppressLint("MissingPermission")
    fun nameOf(address: String): String? = try {
        remoteOrNull(address)?.name?.trim()?.takeIf { it.isNotEmpty() }
    } catch (e: SecurityException) { log.log("bt_name_denied"); null }

    /** Data perangkat (nama, kelas, pilihan jenis pengguna) untuk alamat itu, atau null bila alamat tidak valid. Tidak menyentuh SharedPreferences. */
    @SuppressLint("MissingPermission")
    fun itemOf(address: String): BtDeviceItem? {
        val d = remoteOrNull(address) ?: return null
        return try { d.toItem(bonded = d.bondState == BluetoothDevice.BOND_BONDED) } catch (e: SecurityException) { log.log("bt_name_denied"); null }
    }

    @Suppress("DEPRECATION")
    private fun deviceOf(intent: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        else intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toItem(bonded: Boolean) = BtDeviceItem(
        address = address,
        name = try { name } catch (e: SecurityException) { null },
        bonded = bonded,
        majorClass = try { bluetoothClass?.majorDeviceClass } catch (e: SecurityException) { null },
        deviceClass = try { bluetoothClass?.deviceClass } catch (e: SecurityException) { null },
        kindOverride = kindOverrides[address.uppercase()],
    )

    // Pilihan jenis perangkat per alamat (dari pengguna). SharedPreferences TIDAK boleh disentuh di thread utama (StrictMode DiskReadViolation
    // di log build 116): dimuat di thread latar saat objek dibuat; sebelum selesai, daftar memakai tebakan otomatis dan pilihan muncul pada penyegaran berikutnya.
    private val kindOverrides = java.util.concurrent.ConcurrentHashMap<String, BtDeviceKind>()
    private val kindIo = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "bt-kind-prefs").apply { isDaemon = true } }
    private val kindPrefsRef = java.util.concurrent.atomic.AtomicReference<android.content.SharedPreferences?>(null)

    init {
        kindIo.execute {
            val prefs = context.getSharedPreferences("bt_device_kinds", Context.MODE_PRIVATE)
            for ((k, v) in prefs.all) (v as? String)?.let { n -> BtDeviceKind.values().firstOrNull { it.name == n }?.let { kindOverrides[k] = it } }
            kindPrefsRef.set(prefs)
        }
    }

    fun setKind(address: String, kind: BtDeviceKind?) {
        val key = address.uppercase()
        if (kind == null) kindOverrides.remove(key) else kindOverrides[key] = kind
        kindIo.execute { // berjalan setelah pemuatan awal (satu thread, berurutan)
            val prefs = kindPrefsRef.get() ?: context.getSharedPreferences("bt_device_kinds", Context.MODE_PRIVATE)
            prefs.edit().apply { if (kind == null) remove(key) else putString(key, kind.name) }.apply()
        }
        log.log("bt_kind_set", mapOf("kind" to (kind?.name ?: "AUTO")))
    }
}
