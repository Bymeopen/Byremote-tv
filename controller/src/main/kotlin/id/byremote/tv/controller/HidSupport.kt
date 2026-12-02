package id.byremote.tv.controller

/** Hasil cek dukungan Bluetooth HID di HP ini. Hanya [SUPPORTED] berarti HP berhasil mendaftar sebagai perangkat HID. */
enum class HidSupportVerdict {
    SUPPORTED,
    /** Perangkat tanpa Bluetooth. */
    NO_BLUETOOTH,
    /** Android di bawah 9 (API 28): API BluetoothHidDevice belum ada. */
    API_TOO_OLD,
    BLUETOOTH_OFF,
    /** Izin Perangkat sekitar (BLUETOOTH_CONNECT, Android 12+) belum diberikan. */
    PERMISSION_MISSING,
    /** Sistem menolak mengikat profil HID Device: pabrikan HP tidak menyediakannya. */
    PROFILE_REFUSED,
    /** Profil diminta tetapi layanan tidak menjawab tepat waktu. */
    PROXY_TIMEOUT,
    /** Profil ada, tetapi pendaftaran sebagai perangkat HID ditolak (mungkin dipegang aplikasi lain). */
    REGISTER_REJECTED,
    REGISTER_TIMEOUT,
    /** Sesi Bluetooth aplikasi sedang berjalan atau mengikat; cek ulang setelah selesai. */
    SESSION_BUSY,
}

class HidSupportReport(val verdict: HidSupportVerdict, val sdk: Int, val device: String, val fromLiveSession: Boolean = false)

/** Keadaan layar cek dukungan. */
sealed interface HidSupportUi {
    data object Idle : HidSupportUi
    data object Running : HidSupportUi
    class Done(val report: HidSupportReport) : HidSupportUi
}

object HidSupport {
    const val MIN_SDK = 28

    /**
     * Pemeriksaan awal tanpa menyentuh profil. Mengembalikan hasil bila sudah jelas gagal, null bila probe layak dijalankan.
     * Urutan: fitur, versi Android, status Bluetooth, izin.
     */
    fun precheck(hasBluetoothFeature: Boolean, hasAdapter: Boolean, sdk: Int, enabled: Boolean, permissionGranted: Boolean): HidSupportVerdict? = when {
        !hasBluetoothFeature || !hasAdapter -> HidSupportVerdict.NO_BLUETOOTH
        sdk < MIN_SDK -> HidSupportVerdict.API_TOO_OLD
        !permissionGranted -> HidSupportVerdict.PERMISSION_MISSING
        !enabled -> HidSupportVerdict.BLUETOOTH_OFF
        else -> null
    }

    /** Izin runtime Bluetooth baru berlaku di Android 12 (API 31). */
    fun needsRuntimePermission(sdk: Int): Boolean = sdk >= 31
}
