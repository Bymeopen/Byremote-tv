package id.byremote.tv.controller.ui

/** Keputusan pemulihan pairing, dipisahkan dari ViewModel agar bisa diuji di JVM. */
object PairingRecovery {
    enum class Action { RESTART_SESSION, OFFER_RETRY }

    /**
     * TV menolak sesi pairing. Bila pengguna sudah mengirim kode, sesi lama sudah selesai tetapi TV akan menampilkan kode baru:
     * mulai sesi baru otomatis (pengguna cukup mengetik lagi). Bila TV menolak SEBELUM ada kode, memulai ulang otomatis bisa berputar
     * tanpa henti, jadi tawarkan tombol "Coba lagi".
     */
    fun afterTvRejected(codeSubmitted: Boolean): Action = if (codeSubmitted) Action.RESTART_SESSION else Action.OFFER_RETRY

    /** Koneksi hilang saat pairing: selalu tawarkan "Coba lagi" (tidak ada kode yang bisa dipakai ulang). */
    fun afterConnectionLost(): Action = Action.OFFER_RETRY

    /**
     * Sesi pairing dibatalkan dari luar (Kembali, ketuk ganda, Coba lagi) saat [block] masih berjalan: pembatalan hanya melempar
     * CancellationException, jadi cabang "dibatalkan" tidak pernah jalan dan baris TV setengah jadi (tanpa sidik jari) yang sudah
     * dimasukkan tertinggal. [cleanup] dijalankan di konteks yang tidak bisa dibatalkan, lalu pembatalan diteruskan.
     */
    suspend fun <T> cleanupIfCancelled(cleanup: suspend () -> Unit, block: suspend () -> T): T = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { try { cleanup() } catch (x: Exception) { e.addSuppressed(x) } }
        throw e
    }
}

/** Keputusan siklus hidup sesi TV. */
object SessionRecovery {
    /**
     * Keadaan yang ditampilkan layar Remote. Tanpa controller ([ui] null) padahal ada TV tersimpan (sesi dinonaktifkan layanan), tampilkan
     * keadaan terputus dengan tombol sambung ulang, bukan layar kosong. [hasTv] null = masih memuat: tidak menampilkan apa pun (menghindari kedipan).
     */
    fun remoteState(ui: RemoteUiState?, hasTv: Boolean?): RemoteUiState? =
        ui ?: if (hasTv == true) RemoteUiState.from(emptyList(), null, null, null) else null

    /**
     * Layanan latar bisa menonaktifkan sesi (tombol "Putuskan" di notifikasi, atau 5 menit tanpa UI) sementara proses dan ViewModel masih hidup.
     * Saat UI kembali terlihat, sesi diaktifkan lagi bila ada TV yang dikenal dan tidak ada sesi aktif.
     */
    fun shouldReactivate(activeTvId: Long?, hasKnownTv: Boolean): Boolean = activeTvId == null && hasKnownTv
}

/** Urutan aman melupakan TV: hentikan sesi/loop sambung ulang DULU, baru hapus kredensial. */
object ForgetFlow {
    /**
     * Bila TV yang dilupakan sedang aktif, [deactivate] dipanggil sebelum [forget]. Kalau tidak, loop sambung ulang yang masih berjalan
     * memanggil `identityFor` dan membuat ulang kunci Keystore yang baru saja dihapus (kunci yatim).
     * Kegagalan [forget] (mis. kredensial masih ada, galat Keystore) dilaporkan lewat [onFailure] dan tidak menjatuhkan aplikasi;
     * [kotlinx.coroutines.CancellationException] diteruskan (ia subclass IllegalStateException, jadi tidak boleh ikut tertelan).
     * @return true bila TV benar-benar terlupakan.
     */
    suspend fun forgetSafely(id: Long, isActive: Boolean, deactivate: () -> Unit, forget: suspend (Long) -> Unit, onFailure: (Throwable) -> Unit): Boolean {
        if (isActive) deactivate()
        return try {
            forget(id)
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            onFailure(e); false
        } catch (e: java.security.GeneralSecurityException) {
            onFailure(e); false
        }
    }
}
