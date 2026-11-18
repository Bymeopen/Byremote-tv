package id.byremote.tv.controller.ui

import id.byremote.tv.protocol.PairingFailure
import id.byremote.tv.protocol.PairingSecret

/** Keypad heksadesimal untuk kode pairing 6 karakter (FR-DISC-003): hanya 0-9/A-F yang tersedia dan diterima. */
class PairingCodeModel {
    var code: String = ""
        private set
    var error: PairingFailure? = null
        private set

    val isComplete: Boolean get() = code.length == PairingSecret.CODE_LENGTH
    val canSubmit: Boolean get() = isComplete

    /** @return false bila karakter bukan heksadesimal atau kode sudah penuh. */
    fun append(c: Char): Boolean {
        if (isComplete || c.uppercaseChar() !in KEYS) return false
        code += c.uppercaseChar()
        error = null
        return true
    }

    fun backspace() { code = code.dropLast(1); error = null }
    fun clear() { code = ""; error = null }

    /** Kode salah (ditolak lokal atau oleh TV): pesan tampil, kode dikosongkan agar bisa diketik ulang. */
    fun onRejected(reason: PairingFailure) { error = reason; code = "" }

    companion object {
        /** Susunan tombol keypad. */
        /** Urutan papan angka heksadesimal 4×4 mengikuti contoh desain: 1-2-3-A, 4-5-6-B, 7-8-9-C, D-E-F-0. */
        val KEYS: List<Char> = "123A456B789CDEF0".toList()
    }
}
