package id.byremote.tv.controller

/**
 * Kebijakan murni layanan latar: kapan boleh berhenti sendiri karena idle, dan kapan HID dipulihkan otomatis.
 * Aturan inti: selama HID Bluetooth dinyalakan pengguna ([hidAlwaysOn] aktif dan sesi HID diminta) dan Bluetooth hidup,
 * layanan TIDAK boleh berhenti karena idle, walau belum ada tautan hidup (iklan BLE/menunggu host tetap harus berjalan).
 */
object ServiceIdlePolicy {
    const val IDLE_STOP_MS = 5 * 60_000L

    /** HID dianggap "diinginkan" bila sakelar selalu-aktif menyala, sesi HID sudah dimulai pengguna, dan Bluetooth hidup. */
    fun hidWanted(hidAlwaysOn: Boolean, hidRequested: Boolean, bluetoothEnabled: Boolean): Boolean =
        hidAlwaysOn && hidRequested && bluetoothEnabled

    /** Penghitung idle berikutnya: nol bila UI terlihat, ada tautan hidup, atau HID diinginkan; selain itu bertambah [checkMs]. */
    fun nextIdleMs(prevIdleMs: Long, checkMs: Long, uiVisible: Boolean, hasLiveLink: Boolean, hidWanted: Boolean): Long =
        if (uiVisible || hasLiveLink || hidWanted) 0L else prevIdleMs + checkMs

    fun shouldStop(idleMs: Long, hidWanted: Boolean, hasLiveLink: Boolean, uiVisible: Boolean, idleStopMs: Long = IDLE_STOP_MS): Boolean =
        !hidWanted && !hasLiveLink && !uiVisible && idleMs >= idleStopMs

    /** Pemulihan HID saat aplikasi dibuka dari awal (proses baru): hanya bila sakelar menyala dan entri aktif punya saluran BT_HID. */
    fun shouldRestoreHid(hidAlwaysOn: Boolean, hasBtHidChannel: Boolean): Boolean = hidAlwaysOn && hasBtHidChannel
}
