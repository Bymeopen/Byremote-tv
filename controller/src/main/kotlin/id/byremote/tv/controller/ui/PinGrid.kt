package id.byremote.tv.controller.ui

import id.byremote.tv.controller.RemoteKey

/**
 * Perencana navigasi untuk kisi angka di layar TV (mis. PIN profil Netflix). Remote v2 hanya punya tombol, tanpa kursor mutlak,
 * jadi "loncat ke angka" = urutan panah lalu OK. Tata letak yang diasumsikan, sesuai foto TV Polytron:
 *
 *     1 2 3
 *     4 5 6
 *     7 8 9
 *     0 [hapus]      (0 di kolom kiri; hapus melebar di kolom tengah dan kanan)
 *
 * Asumsi yang BELUM terbukti di semua aplikasi: fokus berhenti di tepi (tidak melingkar), dan fokus tetap di tombol setelah OK.
 * Posisi awal tak diketahui, jadi rencana pertama selalu didahului sinkronisasi ke sudut kiri atas ("1").
 */
object PinGrid {
    data class Cell(val row: Int, val col: Int)

    const val ROWS = 4
    const val COLS = 3
    val HOME = Cell(0, 0)

    /** Hasil rencana: tombol yang dikirim berurutan dan posisi fokus sesudahnya (null = tak diketahui, sinkronkan lagi). */
    data class Plan(val keys: List<RemoteKey>, val endsAt: Cell?)

    fun cellOf(digit: Int): Cell? = when (digit) {
        in 1..9 -> Cell((digit - 1) / COLS, (digit - 1) % COLS)
        0 -> Cell(ROWS - 1, 0)
        else -> null
    }

    /** Sinkronisasi: panah atas dan kiri sebanyak ukuran kisi bermuara di "1" bila fokus berhenti di tepi. */
    private fun resync(): List<RemoteKey> = List(ROWS - 1) { RemoteKey.UP } + List(COLS - 1) { RemoteKey.LEFT }

    fun planDigit(from: Cell?, digit: Int): Plan? {
        val target = cellOf(digit) ?: return null
        val prefix = if (from == null) resync() else emptyList()
        val start = from ?: HOME
        return Plan(prefix + moves(start, target) + RemoteKey.OK, target)
    }

    /** Hapus: sinkron lalu turun ke baris bawah dan geser ke kolom tengah. Sesudahnya posisi dianggap tak diketahui (lebar tombol ambigu). */
    fun planBackspace(from: Cell?): Plan {
        val prefix = if (from == null) resync() else emptyList()
        val start = from ?: HOME
        val keys = prefix + moves(start, Cell(ROWS - 1, 0)) + RemoteKey.RIGHT + RemoteKey.OK
        return Plan(keys, null)
    }

    private fun moves(from: Cell, to: Cell): List<RemoteKey> {
        val h = List(kotlin.math.abs(to.col - from.col)) { if (to.col > from.col) RemoteKey.RIGHT else RemoteKey.LEFT }
        val v = List(kotlin.math.abs(to.row - from.row)) { if (to.row > from.row) RemoteKey.DOWN else RemoteKey.UP }
        // Baris bawah hanya berisi satu sel angka (0, kolom kiri): dari sana naik dulu, ke sana geser ke kolom kiri dulu.
        return if (from.row == ROWS - 1) v + h else h + v
    }
}
