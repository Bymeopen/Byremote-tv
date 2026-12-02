package id.byremote.tv.controller.ui

/** Satu tombol papan ketik aplikasi. [Char] mengirim satu karakter; sisanya aksi. */
sealed interface KbKey {
    data class Char(val ch: kotlin.Char, val label: String = ch.toString()) : KbKey
    data object Backspace : KbKey
    data object Space : KbKey
    data object Enter : KbKey
    data class Layer(val to: KbLayer) : KbKey
}

enum class KbLayer { LETTERS, SYMBOLS }

/**
 * Tata letak papan ketik di dalam aplikasi (bukan keyboard HP): tiap ketukan langsung dikirim ke TV. Hanya karakter yang bisa dikirim sebagai satu
 * tombol Android tanpa Shift (huruf kecil, angka, dan beberapa simbol): huruf besar dan simbol seperti `_` tidak ada karena Remote v2 tidak
 * membawa Shift.
 */
object InAppKeyboardLayout {
    fun rows(layer: KbLayer): List<List<KbKey>> = when (layer) {
        KbLayer.LETTERS -> listOf(
            "qwertyuiop".map { KbKey.Char(it) },
            "asdfghjkl".map { KbKey.Char(it) },
            "zxcvbnm".map<KbKey> { KbKey.Char(it) } + KbKey.Backspace,
            listOf(KbKey.Layer(KbLayer.SYMBOLS), KbKey.Space, KbKey.Char('.'), KbKey.Enter),
        )
        KbLayer.SYMBOLS -> listOf(
            "1234567890".map { KbKey.Char(it) },
            listOf('-', '/', '@', '#', '+', '=', ',', ';', '\'', '*').map { KbKey.Char(it) },
            listOf<KbKey>(KbKey.Char('\\')) + KbKey.Backspace,
            listOf(KbKey.Layer(KbLayer.LETTERS), KbKey.Space, KbKey.Char('.'), KbKey.Enter),
        )
    }

    /** Semua karakter yang bisa dikirim lewat papan ini. */
    fun allChars(): Set<Char> = KbLayer.entries.flatMap { rows(it).flatten() }.filterIsInstance<KbKey.Char>().map { it.ch }.toSet() + ' ' + '\n'
}
