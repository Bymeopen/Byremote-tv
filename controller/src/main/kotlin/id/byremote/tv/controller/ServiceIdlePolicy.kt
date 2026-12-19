package id.byremote.tv.controller

/**
 * Kebijakan murni layanan latar: kapan boleh berhenti sendiri karena idle, dan kapan HID dipulihkan otomatis.
 * Aturan inti: selama HID Bluetooth dinyalakan pengguna ([hidAlwaysOn] aktif dan sesi HID diminta) dan Bluetooth hidup,
 * layanan TIDAK boleh berhenti karena idle, walau belum ada tautan hidup (iklan BLE/menunggu host tetap harus berjalan).
 */
object ServiceIdlePolicy {
    const val IDLE_STOP_MS = 5 * 60_000L

    /**
     * Niat pengguna menjaga HID tetap hidup: sakelar selalu-aktif menyala dan sesi HID diminta. SENGAJA tidak bergantung pada status Bluetooth:
     * Bluetooth dimatikan sementara tidak boleh dihitung sebagai idle (layanan latar bisa berhenti 5 menit kemudian dan HID tidak pulih saat Bluetooth menyala lagi).
     */
    fun hidIntended(hidAlwaysOn: Boolean, hidRequested: Boolean): Boolean = hidAlwaysOn && hidRequested

    /** Pemulihan saat Bluetooth menyala lagi: hanya bila HID memang diinginkan dan ada alamat entri aktif untuk disambungkan. */
    fun shouldRecoverOnBluetoothOn(hidAlwaysOn: Boolean, hidRequested: Boolean, hasAddress: Boolean): Boolean =
        hidIntended(hidAlwaysOn, hidRequested) && hasAddress

    /**
     * Kebijakan satu-satunya untuk "apakah activate() menyalakan HID". Pilihan manual entri BT_HID oleh pengguna (memilih entri, selesai pairing) = niat
     * menyalakan HID. Pemulihan otomatis (aplikasi dibuka ulang, sambung ulang, entri pengganti setelah hapus) menghormati sakelar [hidAlwaysOn],
     * tetapi HID yang sedang diminta ([hidRequested], mis. panduan pairing) tidak dimatikan diam-diam oleh aktivasi ulang.
     */
    fun shouldStartHid(manualPick: Boolean, hidAlwaysOn: Boolean, hidRequested: Boolean): Boolean = manualPick || hidAlwaysOn || hidRequested

    /** Entri otomatis untuk perangkat BLE yang menyambung sendiri: hanya saat HID diminta dan host sudah terpasang (bond). */
    fun mayAutoCreateEntry(hidRequested: Boolean, hostBonded: Boolean): Boolean = hidRequested && hostBonded

    /** HID dianggap "berjalan sekarang" bila sakelar selalu-aktif menyala, sesi HID sudah dimulai pengguna, dan Bluetooth hidup. */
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
