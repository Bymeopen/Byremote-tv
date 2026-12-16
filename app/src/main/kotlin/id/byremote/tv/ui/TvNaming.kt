package id.byremote.tv.ui

/** Penamaan entri TV. */
object TvNaming {
    /** "<nama TV aktif> (Bluetooth)"; akhiran tidak digandakan, nama kosong/sama dengan "Bluetooth" jadi "Bluetooth" saja. */
    fun bluetoothEntry(activeName: String?, bluetoothLabel: String): String {
        val suffix = " ($bluetoothLabel)"
        val base = activeName.orEmpty().trim().removeSuffix(suffix).trim()
        return if (base.isBlank() || base == bluetoothLabel) bluetoothLabel else base + suffix
    }
}
