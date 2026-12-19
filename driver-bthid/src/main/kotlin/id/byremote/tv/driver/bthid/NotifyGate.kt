package id.byremote.tv.driver.bthid

/**
 * Gerbang satu-notifikasi-sekali-jalan untuk GATT. Berbeda dari Semaphore(1): izin tidak pernah lebih dari satu (release berulang/terlambat
 * idempoten), dan gerbang yang terlalu lama dipegang (onNotificationSent tak datang) bisa dipaksa lepas lewat [expireIfStuck].
 * Waktu disuntikkan lewat [clock] (milidetik) supaya bisa dites dengan jam palsu.
 */
class NotifyGate(private val stuckMs: Long = 1_000L, private val clock: () -> Long) {
    private var held = false
    private var since = 0L

    @Synchronized fun tryAcquire(): Boolean { if (held) return false; held = true; since = clock(); return true }

    /** Melepas gerbang; false bila memang tidak sedang dipegang (panggilan terlambat/ganda: tidak menambah izin). */
    @Synchronized fun release(): Boolean { val was = held; held = false; return was }

    /** Putus sambungan: buang kepemilikan supaya sambungan berikutnya tidak terkunci. */
    @Synchronized fun drain() { held = false }

    @Synchronized fun isHeld(): Boolean = held

    /** True bila gerbang dipegang lebih dari [stuckMs] tanpa dilepas; gerbang dipaksa lepas. */
    @Synchronized fun expireIfStuck(): Boolean {
        if (!held || clock() - since < stuckMs) return false
        held = false; return true
    }
}
