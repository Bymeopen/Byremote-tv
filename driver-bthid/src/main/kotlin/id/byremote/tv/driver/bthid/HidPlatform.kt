package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel

/**
 * Batas tipis ke `BluetoothHidDevice` (adaptor Android di `app`, M5). Semua hasil datang **hanya** lewat callback
 * ke [BtHidManager]: dokumentasi resmi menyatakan status registrasi tidak terkait nilai kembalian `registerApp` [Fakta].
 * Parameter `generation` dibawa adaptor dan dikembalikan pada setiap callback agar callback basi diabaikan.
 */
interface HidPlatform {
    /** `getProfileProxy(HID_DEVICE)`; hasil: [BtHidManager.onProxyReady]. */
    fun bindProfile(generation: Long)
    /** `registerApp`; hasil: [BtHidManager.onAppStatusChanged]. */
    fun register(generation: Long, descriptor: ByteArray)
    fun unregister()
    fun connect(address: String): Boolean
    fun disconnect(address: String): Boolean
    fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean
    /** Melepas proxy profil. */
    fun release()
    /**
     * false bila alamat peer di callback bisa berbeda dari alamat yang tersimpan (LE memakai alamat acak yang berganti, identitas baru dikenal setelah bond).
     * Penolakan sambungan dari alamat asing hanya masuk akal bila alamatnya stabil (Bluetooth klasik).
     */
    val peerAddressStable: Boolean get() = true
    /**
     * Nomor percobaan registrasi (0 = pertama). Diisi manager sebelum [register]; platform boleh mengubah parameter pada percobaan ulang
     * (mis. membuang QoS khusus) bila registrasi pertama tidak pernah dijawab sistem.
     */
    var registerAttempt: Int
        get() = 0
        set(_) {}
}

enum class LinkEvent { CONNECTED, DISCONNECTED }

sealed interface HidState {
    data object Idle : HidState
    data object ProxyBinding : HidState
    data object Registering : HidState
    data object Registered : HidState
    data class Connecting(val address: String) : HidState
    data class Connected(val address: String) : HidState
    data class Disconnecting(val address: String) : HidState
    /** Profil HID tidak tersedia (FR-BT-005); pulih bila callback datang terlambat. */
    data object ProfileUnavailable : HidState
    /** Aplikasi lain kemungkinan memegang HID Device (FR-BT-004); pulih bila registrasi akhirnya berhasil. */
    data object RegisterConflict : HidState
    data object BluetoothOff : HidState
}

sealed interface HidNotice {
    data object ProfileUnavailable : HidNotice
    data object RegisterConflict : HidNotice
    /** "Sambungkan dari menu Bluetooth TV" (FR-BT-003). */
    data object ReconnectGaveUp : HidNotice
    data object ReRegistered : HidNotice
}

/**
 * Pembungkus [HidPlatform] yang mencatat setiap panggilan ke platform (DEBUG) dan kegagalannya (WARN). Isi report tidak dicatat;
 * sendReport hanya dicatat bila gagal (laporan berhasil diringkas oleh [HidInput]).
 */
class LoggingHidPlatform(private val inner: HidPlatform, private val log: DiagLog) : HidPlatform {
    override fun bindProfile(generation: Long) { log.log("hid_platform_bind", mapOf("generation" to generation), LogLevel.DEBUG); inner.bindProfile(generation) }
    override fun register(generation: Long, descriptor: ByteArray) { log.log("hid_platform_register", mapOf("generation" to generation, "descriptor_bytes" to descriptor.size), LogLevel.DEBUG); inner.register(generation, descriptor) }
    override fun unregister() { log.log("hid_platform_unregister", level = LogLevel.DEBUG); inner.unregister() }
    override fun connect(address: String): Boolean = inner.connect(address).also { log.log("hid_platform_connect", mapOf("address" to address, "accepted" to it), if (it) LogLevel.DEBUG else LogLevel.WARN) }
    override fun disconnect(address: String): Boolean = inner.disconnect(address).also { log.log("hid_platform_disconnect", mapOf("address" to address, "accepted" to it), LogLevel.DEBUG) }
    override fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean =
        inner.sendReport(address, reportId, data).also { if (!it) log.log("hid_report_failed", mapOf("report_id" to reportId, "bytes" to data.size), LogLevel.WARN) }
    override val peerAddressStable: Boolean get() = inner.peerAddressStable
    override fun release() { log.log("hid_platform_release", level = LogLevel.DEBUG); inner.release() }
    override var registerAttempt: Int
        get() = inner.registerAttempt
        set(value) { inner.registerAttempt = value }
}
