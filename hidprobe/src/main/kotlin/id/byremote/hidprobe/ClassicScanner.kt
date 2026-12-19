package id.byremote.hidprobe

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Sisi penerima Bluetooth klasik: mencari perangkat, memasangkan (bond), dan memeriksa UUID SDP. HP yang terpasang sebagai perangkat HID
 * harus mengiklankan UUID 0x1124 (HID); inilah yang dicari TV. Setelah terpasang, Android memperlakukannya sebagai perangkat input
 * dan event-nya muncul di tab Input.
 */
@SuppressLint("MissingPermission")
class ClassicScanner(private val context: Context, private val log: (String) -> Unit) {
    data class Item(val address: String, val name: String?, val bond: String, val type: String, val hid: Boolean?, val uuids: List<String>)

    val items = MutableStateFlow<List<Item>>(emptyList())
    val discovering = MutableStateFlow(false)
    private val adapter: BluetoothAdapter? get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val seen = LinkedHashMap<String, Item>()
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                else @Suppress("DEPRECATION") i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            when (i.action) {
                BluetoothDevice.ACTION_FOUND -> dev?.let { remember(it) }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> { discovering.value = false; log("Klasik: pencarian selesai, ${seen.size} perangkat") }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> dev?.let { log("Klasik: bond ${it.address} -> ${bondName(it.bondState)}"); remember(it); if (it.bondState == BluetoothDevice.BOND_BONDED) it.fetchUuidsWithSdp() }
                BluetoothDevice.ACTION_UUID -> dev?.let { remember(it) }
            }
        }
    }

    private fun bondName(s: Int) = when (s) { BluetoothDevice.BOND_BONDED -> "terpasang"; BluetoothDevice.BOND_BONDING -> "memasangkan"; else -> "belum" }
    private fun typeName(t: Int) = when (t) { BluetoothDevice.DEVICE_TYPE_CLASSIC -> "klasik"; BluetoothDevice.DEVICE_TYPE_LE -> "LE"; BluetoothDevice.DEVICE_TYPE_DUAL -> "dual"; else -> "?" }

    private fun remember(d: BluetoothDevice) {
        val uuids = d.uuids?.map { GattNames.name(it.uuid) }.orEmpty()
        val hid = d.uuids?.let { u -> u.any { GattNames.short16(it.uuid) == GattNames.CLASSIC_HID } }
        seen[d.address] = Item(d.address, d.name, bondName(d.bondState), typeName(d.type), hid, uuids)
        items.value = seen.values.toList()
    }

    fun start() {
        val a = adapter ?: run { log("Klasik: adaptor tidak tersedia"); return }
        if (!registered) {
            val f = IntentFilter().apply { addAction(BluetoothDevice.ACTION_FOUND); addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED); addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED); addAction(BluetoothDevice.ACTION_UUID) }
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED) else context.registerReceiver(receiver, f)
            registered = true
        }
        a.bondedDevices.orEmpty().forEach { remember(it) }
        try { discovering.value = a.startDiscovery(); log("Klasik: pencarian dimulai=${discovering.value}") } catch (e: SecurityException) { log("Klasik: izin pencarian ditolak") }
    }

    fun stop() {
        try { adapter?.cancelDiscovery() } catch (e: SecurityException) { log("Klasik: izin menghentikan pencarian ditolak") }
        discovering.value = false
        if (registered) { try { context.unregisterReceiver(receiver) } catch (e: IllegalArgumentException) { log("Klasik: receiver sudah dilepas") }; registered = false }
    }

    fun bond(address: String) { val d = adapter?.getRemoteDevice(address) ?: return; log("Klasik: createBond($address) -> ${d.createBond()}") }
    /**
     * Host aktif: minta sistem menyambung profil HID Host ke [address] (profil 4 = HID_HOST). Metode `connect` pada proxy ini tersembunyi
     * dan umumnya butuh izin sistem, jadi pemanggilan sering ditolak; hasil dan alasannya dicatat agar jelas apakah penolakan berasal dari Android atau dari pengirim.
     * Pada pengirim yang tidak mengiklankan HID (0x1124) tidak ada yang bisa disambung apa pun hasilnya.
     */
    fun connectHost(address: String) {
        val bt = adapter ?: return
        val d = bt.getRemoteDevice(address)
        log("Klasik: sambung host ke $address; HID 0x1124 di SDP: ${d.uuids?.any { GattNames.short16(it.uuid) == GattNames.CLASSIC_HID } ?: "belum diketahui"}")
        val listener = object : android.bluetooth.BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: android.bluetooth.BluetoothProfile) {
                try {
                    val ok = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java).invoke(proxy, d)
                    log("Klasik: HID host connect($address) -> $ok")
                } catch (e: Exception) {
                    log("Klasik: HID host connect($address) DITOLAK ${(e.cause ?: e).javaClass.simpleName}: ${(e.cause ?: e).message}")
                } finally { bt.closeProfileProxy(profile, proxy) }
            }
            override fun onServiceDisconnected(profile: Int) {}
        }
        val started = try { bt.getProfileProxy(context, listener, HID_HOST_PROFILE) } catch (e: SecurityException) { log("Klasik: getProfileProxy ditolak: ${e.message}"); false }
        log("Klasik: getProfileProxy(HID_HOST) -> $started")
        // Cadangan yang selalu tersedia: ambil ulang layanan (SDP) supaya HID yang baru diiklankan terbaca.
        d.fetchUuidsWithSdp()
    }
    private companion object { const val HID_HOST_PROFILE = 4 }

    fun refreshUuids(address: String) { val d = adapter?.getRemoteDevice(address) ?: return; log("Klasik: fetchUuidsWithSdp($address) -> ${d.fetchUuidsWithSdp()}") }
}
