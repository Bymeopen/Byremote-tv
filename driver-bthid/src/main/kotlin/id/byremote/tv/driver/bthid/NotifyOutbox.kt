package id.byremote.tv.driver.bthid

/** Satu report keluar (isi tanpa Report ID). */
class OutReport(val address: String, val reportId: Int, val data: ByteArray)

/**
 * Antrean keluar notifikasi HID: FIFO ringan, tanpa menunggu/menahan pemanggil. Aturan:
 * - urutan report non-mouse (mis. tekan lalu lepas tombol) selalu terjaga dan TIDAK pernah dibuang karena gerbang sibuk;
 * - gerak mouse murni digabung ([MouseReportMerger]) selagi notifikasi sebelumnya belum selesai; sebelum report lain masuk,
 *   gerak yang menunggu dimasukkan lebih dulu ke antrean sehingga urutan gerak -> tombol tidak tertukar;
 * - satu notifikasi sekali jalan lewat [NotifyGate]; [onSent] melepas dan mengirim berikutnya.
 * [send] dipanggil di bawah kunci internal (hanya panggilan binder sekali jalan, tidak memblokir lama).
 */
class NotifyOutbox(
    private val gate: NotifyGate,
    private val send: (OutReport) -> Boolean,
    private val onFailed: (OutReport) -> Unit = {},
    private val onStuck: () -> Unit = {},
    private val maxQueue: Int = 256,
) {
    private val lock = Any()
    private val queue = ArrayDeque<OutReport>()
    private val merger = MouseReportMerger()
    private var mergerAddress: String? = null
    private var inFlight: OutReport? = null
    /** Callback dari notifikasi yang sudah dilepas paksa mungkin masih datang (tanpa penanda pengirim): yang pertama datang diabaikan. */
    private var lateExpected = false
    private var lateIgnored = false

    /** False hanya bila antrean penuh (macet berkepanjangan); selain itu laporan diterima dan akan dikirim berurutan. */
    fun submit(address: String, reportId: Int, data: ByteArray): Boolean = synchronized(lock) {
        if (reportId == ReportId.MOUSE && (merger.isEmpty || mergerAddress == address) && merger.canMerge(data)) {
            merger.add(data); mergerAddress = address
        } else {
            flushMerger()
            if (queue.size >= maxQueue) return false
            queue.addLast(OutReport(address, reportId, data))
        }
        pump(); true
    }

    /** Dipanggil dari onNotificationSent. Mengembalikan report id yang baru selesai (null bila tidak ada yang tercatat). */
    fun onSent(): Int? = synchronized(lock) {
        if (lateExpected) { lateExpected = false; lateIgnored = true; return null }
        lateIgnored = false
        val done = inFlight?.reportId; inFlight = null
        gate.release(); pump(); done
    }

    /** Pengawas waktu: bila gerbang macet dilepas paksa lalu antrean dilanjutkan. */
    fun tick() = synchronized(lock) { pump() }

    /** Putus sambungan: kosongkan semuanya dan bebaskan gerbang. */
    fun clear() = synchronized(lock) { queue.clear(); merger.clear(); mergerAddress = null; inFlight = null; lateExpected = false; lateIgnored = false; gate.drain() }

    /**
     * Satu host putus: buang hanya milik alamat itu. Host lain yang masih tersambung (mis. perangkat BLE asing yang sekadar menyambung ke iklan terbuka)
     * tidak boleh kehilangan antrean dan notifikasi yang sedang berjalan; gerbang hanya dibebaskan bila yang berjalan memang milik alamat itu.
     */
    fun clear(address: String) = synchronized(lock) {
        queue.removeAll { it.address == address }
        if (mergerAddress == address) { merger.clear(); mergerAddress = null }
        if (inFlight?.address == address) { inFlight = null; lateExpected = false; lateIgnored = false; gate.drain(); pump() }
    }

    fun pending(): Int = synchronized(lock) { queue.size + if (merger.isEmpty) 0 else 1 }

    private fun flushMerger() {
        val a = mergerAddress ?: return
        while (true) { val b = merger.take() ?: break; queue.addLast(OutReport(a, ReportId.MOUSE, b)) }
    }

    private fun pump() {
        if (gate.expireIfStuck()) {
            inFlight = null
            // Macet lagi tepat setelah mengabaikan satu callback: callback itu ternyata milik notifikasi ini (yang lama benar-benar hilang).
            lateExpected = !lateIgnored; lateIgnored = false
            onStuck()
        }
        while (true) {
            if (queue.isEmpty() && merger.isEmpty) return
            if (!gate.tryAcquire()) return
            val item = queue.removeFirstOrNull() ?: merger.take()?.let { OutReport(mergerAddress ?: "", ReportId.MOUSE, it) }
            if (item == null) { gate.release(); return }
            if (send(item)) { inFlight = item; return }
            gate.release(); onFailed(item)
        }
    }
}
