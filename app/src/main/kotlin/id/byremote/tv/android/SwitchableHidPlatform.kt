package id.byremote.tv.android

import id.byremote.tv.driver.bthid.HidPlatform

/**
 * Memilih transport HID (klasik BluetoothHidDevice atau percobaan BLE/HOGP). Pilihan dikunci saat [bindProfile] dan dipakai sampai
 * [release], sehingga mengubah [useBle] di tengah sesi tidak membuat unregister/release jatuh ke transport yang salah.
 */
class SwitchableHidPlatform(private val classic: HidPlatform, private val ble: HidPlatform) : HidPlatform {
    @Volatile var useBle: Boolean = false
    @Volatile private var active: HidPlatform = classic

    override fun bindProfile(generation: Long) { active = if (useBle) ble else classic; active.bindProfile(generation) }
    override fun register(generation: Long, descriptor: ByteArray) = active.register(generation, descriptor)
    override fun unregister() = active.unregister()
    override fun connect(address: String) = active.connect(address)
    override fun disconnect(address: String) = active.disconnect(address)
    override fun sendReport(address: String, reportId: Int, data: ByteArray) = active.sendReport(address, reportId, data)
    override val peerAddressStable: Boolean get() = active.peerAddressStable
    override fun release() = active.release()
    // Harus diteruskan: tanpa ini percobaan registrasi ulang tetap memakai parameter percobaan pertama (terlihat di log build 111: attempt=0 pada ketiga percobaan).
    override var registerAttempt: Int
        get() = active.registerAttempt
        set(value) { active.registerAttempt = value }
}
