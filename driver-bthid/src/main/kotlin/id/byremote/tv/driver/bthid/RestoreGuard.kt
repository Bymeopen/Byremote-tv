package id.byremote.tv.driver.bthid

/**
 * Menentukan apakah langganan notifikasi host terpasang boleh dipulihkan otomatis saat menyambung ulang. Host yang berulang kali memutus
 * dengan cepat (>= [maxShort] sambungan lebih singkat dari [shortMs] dalam [windowMs]) tidak dipulihkan lagi sampai CCCD nyata ditulis.
 */
class RestoreGuard(
    private val shortMs: Long = 3_000L,
    private val windowMs: Long = 30_000L,
    private val maxShort: Int = 3,
    private val clock: () -> Long,
) {
    private val connectedAt = HashMap<String, Long>()
    private val lastLife = HashMap<String, Long>()
    private val shorts = HashMap<String, ArrayDeque<Long>>()

    /** Umur sambungan sebelumnya (ms) untuk alamat ini, null bila belum pernah. Panggil sebelum [connected] untuk sambungan baru. */
    @Synchronized fun lastLifeMs(address: String): Long? = lastLife[address]

    @Synchronized fun connected(address: String) { connectedAt[address] = clock() }

    /** Mengembalikan umur sambungan yang baru berakhir (null bila tidak tercatat). */
    @Synchronized fun disconnected(address: String): Long? {
        val start = connectedAt.remove(address) ?: return null
        val now = clock(); val life = now - start
        lastLife[address] = life
        if (life < shortMs) shorts.getOrPut(address) { ArrayDeque() }.addLast(now)
        return life
    }

    @Synchronized fun allowRestore(address: String): Boolean {
        val q = shorts[address] ?: return true
        val now = clock()
        while (q.isNotEmpty() && now - q.first() > windowMs) q.removeFirst()
        return q.size < maxShort
    }

    /** CCCD nyata ditulis host: pemulihan boleh lagi. */
    @Synchronized fun realCccd(address: String) { shorts.remove(address) }

    @Synchronized fun clear() { connectedAt.clear(); lastLife.clear(); shorts.clear() }
}
