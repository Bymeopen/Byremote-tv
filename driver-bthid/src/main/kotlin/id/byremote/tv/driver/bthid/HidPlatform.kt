package id.byremote.tv.driver.bthid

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
