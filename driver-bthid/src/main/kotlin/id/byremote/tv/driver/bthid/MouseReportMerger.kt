package id.byremote.tv.driver.bthid

/**
 * Menggabungkan report mouse yang menunggu giliran kirim. BLE hanya boleh satu notifikasi sekali jalan (menunggu onNotificationSent,
 * satu interval koneksi ±7-50 ms) sedangkan layar sentuh menghasilkan 60-120 gerak per detik: tanpa penggabungan sebagian besar
 * gerak ditolak ("sibuk") dan kursor hanya bergerak sedikit. Selisih X/Y/roda dijumlahkan; tombol harus sama dengan yang menunggu.
 * Tidak aman untuk banyak thread sendiri: pemanggil memegang kunci.
 */
class MouseReportMerger {
    private var buttons = 0
    private var dx = 0; private var dy = 0; private var wheel = 0; private var pan = 0

    val isEmpty: Boolean get() = dx == 0 && dy == 0 && wheel == 0 && pan == 0

    /** [report] = isi report tanpa Report ID: tombol, X, Y, roda, pan. Hanya gerak murni yang boleh digabung; perubahan tombol harus dikirim sendiri dan berurutan. */
    fun canMerge(report: ByteArray): Boolean {
        if (report.size < HidDescriptors.MOUSE_REPORT_BYTES) return false
        val moves = report[1].toInt() != 0 || report[2].toInt() != 0 || report[3].toInt() != 0 || report[4].toInt() != 0
        return moves && (isEmpty || (report[0].toInt() and 0x1F) == buttons)
    }

    fun add(report: ByteArray) {
        if (isEmpty) buttons = report[0].toInt() and 0x1F
        dx += report[1].toInt(); dy += report[2].toInt(); wheel += report[3].toInt(); pan += report[4].toInt()
    }

    /** Satu report berisi sebanyak mungkin (maks. ±127 per sumbu); sisanya tetap menunggu. Null bila tidak ada yang menunggu. */
    fun take(): ByteArray? {
        if (isEmpty) return null
        val out = HidDescriptors.mouseReport(buttons, dx, dy, wheel, pan)
        dx -= dx.coerceIn(-127, 127); dy -= dy.coerceIn(-127, 127); wheel -= wheel.coerceIn(-127, 127); pan -= pan.coerceIn(-127, 127)
        return out
    }

    fun clear() { buttons = 0; dx = 0; dy = 0; wheel = 0; pan = 0 }
}
