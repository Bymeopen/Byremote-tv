package id.byremote.tv.controller

/**
 * Mencegah potret lingkungan (`sys_env`/`net_env`) berulang tiap aplikasi dibuka (UXR-135): hanya kelompok yang isi **stabilnya** berubah sejak pencatatan terakhir
 * yang dikembalikan. Kolom yang selalu berubah (uptime, umur proses, memori kosong, RSSI) tidak dihitung sebagai perubahan.
 */
class EnvDedup(private val volatileKeys: Set<String> = VOLATILE) {
    private var last: Map<String, Map<String, String>> = emptyMap()

    /** Nama kelompok yang berubah (semua pada panggilan pertama); keadaan terakhir diperbarui. */
    fun changedGroups(groups: Map<String, Map<String, String>>): Set<String> {
        val stable = groups.mapValues { (_, fields) -> fields.filterKeys { it !in volatileKeys } }
        val changed = stable.filter { (name, fields) -> last[name] != fields }.keys
        last = stable
        return changed
    }

    companion object {
        val VOLATILE = setOf("uptime_ms", "process_age_ms", "mem_avail_mb", "wifi_rssi_bucket", "wifi_link_mbps", "reason")
    }
}
