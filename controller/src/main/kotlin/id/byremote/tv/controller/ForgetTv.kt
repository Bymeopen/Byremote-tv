package id.byremote.tv.controller

/** Penyimpanan kunci klien dan pin sertifikat per TV (Keystore di Android; palsu di tes). */
interface CredentialStore {
    fun deleteAll(tvId: Long)
    fun hasAny(tvId: Long): Boolean
}

interface TvStore {
    suspend fun delete(tvId: Long)
}

/** FR-SET-004: "Lupakan TV" menghapus kunci klien dan pin sertifikat, lalu catatan TV. Kredensial dihapus lebih dulu. */
class ForgetTv(private val credentials: CredentialStore, private val tvs: TvStore, private val log: DiagLog) {
    suspend fun forget(tvId: Long) {
        credentials.deleteAll(tvId)
        check(!credentials.hasAny(tvId)) { "kredensial TV $tvId masih ada setelah dihapus" }
        tvs.delete(tvId)
        log.log("tv_forgotten", mapOf("tv" to tvId))
    }
}
