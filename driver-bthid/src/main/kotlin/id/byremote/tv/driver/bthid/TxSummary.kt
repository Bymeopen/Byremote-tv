package id.byremote.tv.driver.bthid

/** Ringkasan kirim per report id dalam jendela [windowMs]; hanya hitungan dan status, tidak pernah isi report. */
class TxSummary(private val windowMs: Long = 5_000L, private val clock: () -> Long) {
    class Row(val reportId: Int, val sent: Int, val failed: Int, val lastStatus: Int?)
    private class Acc { var sent = 0; var failed = 0; var status: Int? = null }
    private val acc = java.util.TreeMap<Int, Acc>()
    private var start = 0L

    @Synchronized private fun a(id: Int): Acc { if (acc.isEmpty()) start = clock(); return acc.getOrPut(id) { Acc() } }
    @Synchronized fun sent(reportId: Int) { a(reportId).sent++ }
    @Synchronized fun failed(reportId: Int) { a(reportId).failed++ }
    @Synchronized fun status(reportId: Int, status: Int) { a(reportId).status = status }

    /** Baris ringkasan bila jendela sudah lewat dan ada pengiriman; jendela lalu direset. Null bila belum waktunya. */
    @Synchronized fun poll(): List<Row>? {
        if (acc.isEmpty() || clock() - start < windowMs) return null
        val rows = acc.map { Row(it.key, it.value.sent, it.value.failed, it.value.status) }
        acc.clear(); return rows
    }
}
