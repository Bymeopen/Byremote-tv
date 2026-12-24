package id.byremote.hidprobe

/**
 * Antrean operasi GATT klien: satu operasi berjalan sekali; yang ditolak sistem dilewati, yang tidak dijawab dibatasi waktunya.
 * Penjadwal disuntikkan ([schedule]/[unschedule]) supaya bisa diuji tanpa Looper.
 */
class GattOpQueue(
    private val schedule: (Runnable, Long) -> Unit,
    private val unschedule: (Runnable) -> Unit,
    private val line: (String) -> Unit,
    private val bond: () -> String,
) {
    private val ops = ArrayDeque<Pair<String, () -> Boolean>>()
    private var timeouts = 0
    private var currentOp: String? = null
    private var aborted = false

    private val opTimeout = Runnable { onTimeout() }

    @Synchronized fun add(label: String, op: () -> Boolean) { ops += label to op }

    /** Antrean kosong untuk sambungan yang baru selesai menemukan layanan. */
    @Synchronized fun reset() { abort(); aborted = false }

    /** Membuang semua operasi dan batas waktu yang menunggu (sambungan putus atau ditutup). */
    @Synchronized fun abort() { unschedule(opTimeout); ops.clear(); timeouts = 0; currentOp = null; aborted = true }

    @Synchronized private fun onTimeout() {
        timeouts++
        line("TIDAK DIJAWAB dalam ${OP_TIMEOUT_MS / 1000} dtk: ${currentOp ?: "?"} (bond=${bond()}). Kemungkinan: perangkat tidak membalas, atau enkripsi/bond tidak cocok di salah satu sisi")
        if (timeouts >= 2) { line("dua operasi berturut-turut tidak dijawab: inspeksi dihentikan. Kirim juga log HP pengirim (cari ble_read, ble_conn, ble_stale_callback)"); ops.clear(); currentOp = null } else next()
    }

    /** Menjalankan operasi berikutnya; tanpa efek setelah [abort] sampai [reset]. */
    @Synchronized fun next() {
        if (aborted) return // jawaban terlambat setelah putus
        unschedule(opTimeout)
        while (true) {
            val (label, op) = ops.removeFirstOrNull() ?: run { currentOp = null; line("inspeksi selesai; tekan tombol perangkat pengirim untuk melihat notifikasi report"); return }
            currentOp = label
            if (op()) { schedule(opTimeout, OP_TIMEOUT_MS); return }
            line("operasi GATT ditolak sistem, dilewati: $label")
        }
    }

    private companion object { const val OP_TIMEOUT_MS = 8_000L }
}
