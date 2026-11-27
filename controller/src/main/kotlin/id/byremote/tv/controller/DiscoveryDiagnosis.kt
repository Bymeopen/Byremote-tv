package id.byremote.tv.controller

/**
 * Kesimpulan diagnosis pencarian TV dari hitungan mDNS (murni, agar bisa diuji di JVM).
 * Layanan target = `_androidtvremote2._tcp`; layanan pembanding (probe) = `_googlecast._tcp`, yang diiklankan hampir semua Google TV/Chromecast.
 * Kegunaannya membedakan "mDNS tidak sampai ke HP" dari "TV tidak mengiklankan layanan remote".
 */
object DiscoveryDiagnosis {
    /** Di bawah ini pencarian dianggap terlalu singkat untuk disimpulkan (pengguna keluar layar). */
    const val MIN_CONCLUSIVE_MS = 8_000L

    enum class Verdict(val label: String) {
        STARTED_FAILED("start_failed"),
        FOUND("found_ok"),
        TOO_SHORT("too_short"),
        /** Perangkat lain di jaringan terlihat (probe) tetapi TV target tidak: layanan remote TV mati atau OS TV lain. */
        TARGET_MISSING("target_missing_probe_ok"),
        /** Tidak ada layanan mDNS apa pun: multicast diblokir (isolasi AP/router/Wi-Fi hemat daya) atau tidak ada TV di jaringan. */
        NO_MDNS("no_mdns_at_all"),
        /** Layanan target tidak terlihat dan pembanding tidak berjalan/gagal: tidak bisa membedakan penyebabnya. */
        TARGET_MISSING_NO_PROBE("target_missing_probe_unavailable"),
        /** Layanan terlihat tetapi tidak bisa di-resolve: masalah resolusi NsdManager, bukan jaringan. */
        RESOLVE_PROBLEM("seen_but_unresolved"),
    }

    /** Urutan prioritas penting: gagal mulai > ditemukan > terlalu singkat (resolve bisa masih berjalan sampai 5 dtk) > masalah resolve > probe. */
    fun verdict(startFailed: Boolean, targetFound: Int, targetResolved: Int, probeFound: Int, elapsedMs: Long, probeUsable: Boolean = true): Verdict = when {
        startFailed -> Verdict.STARTED_FAILED
        targetResolved > 0 -> Verdict.FOUND
        elapsedMs < MIN_CONCLUSIVE_MS -> Verdict.TOO_SHORT
        targetFound > 0 -> Verdict.RESOLVE_PROBLEM
        !probeUsable -> Verdict.TARGET_MISSING_NO_PROBE
        probeFound > 0 -> Verdict.TARGET_MISSING
        else -> Verdict.NO_MDNS
    }
}
