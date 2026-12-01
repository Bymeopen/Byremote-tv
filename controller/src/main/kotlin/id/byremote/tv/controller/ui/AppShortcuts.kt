package id.byremote.tv.controller.ui

/** Pintasan aplikasi (FR-NET-004). Tautan bawaan adalah dugaan umum dan [Belum diverifikasi] terhadap TV nyata (S-03). */
data class AppShortcut(val name: String, val link: String)

enum class ShortcutError { NAME_EMPTY, NAME_TOO_LONG, LINK_EMPTY, LINK_INVALID, DUPLICATE_NAME, TOO_MANY }

object AppShortcuts {
    const val MAX_ITEMS = 24
    const val MAX_NAME = 24
    const val MAX_LINK = 512

    /**
     * Tautan peluncur Play Store (`market://launch?id=<paket>`): TV membuka APLIKASI yang sudah terpasang, bukan halaman web.
     * Alamat web biasa (versi lama) dibuka di browser pada uji nyata di TV Polytron Android 14. Nama paket Android TV:
     * YouTube, Netflix, Prime Video, Spotify terverifikasi dari sumber umum; Disney+ Hotstar dari listing APKMirror;
     * Vidio TV belum terverifikasi sehingga tetap tautan web (dapat disunting pengguna).
     */
    val DEFAULTS = listOf(
        AppShortcut("YouTube", "market://launch?id=com.google.android.youtube.tv"),
        AppShortcut("Netflix", "market://launch?id=com.netflix.ninja"),
        AppShortcut("Prime Video", "market://launch?id=com.amazon.amazonvideo.livingroom"),
        AppShortcut("Disney+ Hotstar", "market://launch?id=in.startv.hotstar.dplus.tv"),
        AppShortcut("Vidio", "https://www.vidio.com"),
        AppShortcut("Spotify", "market://launch?id=com.spotify.tv.android"),
    )

    /** Tautan bawaan versi lama; pintasan yang masih persis begini dipindah ke tautan baru (yang sudah disunting pengguna tidak disentuh). */
    private val LEGACY = mapOf(
        "YouTube" to "https://www.youtube.com",
        "Netflix" to "https://www.netflix.com",
        "Prime Video" to "https://app.primevideo.com",
        "Disney+ Hotstar" to "https://www.hotstar.com",
        "Spotify" to "https://open.spotify.com",
    )

    /** `skema://sesuatu` tanpa spasi/karakter kontrol. Tidak memeriksa apakah TV menanganinya (tidak ada balasan di protokol). */
    private val LINK = Regex("""^[A-Za-z][A-Za-z0-9+.\-]*://\S+$""")

    /**
     * @param editing indeks yang sedang disunting (dikecualikan dari cek nama kembar), atau null untuk tambah baru.
     * @return null bila valid.
     */
    fun validate(list: List<AppShortcut>, editing: Int?, name: String, link: String): ShortcutError? {
        val n = name.trim(); val l = link.trim()
        return when {
            n.isEmpty() -> ShortcutError.NAME_EMPTY
            n.length > MAX_NAME -> ShortcutError.NAME_TOO_LONG
            l.isEmpty() -> ShortcutError.LINK_EMPTY
            l.length > MAX_LINK || !LINK.matches(l) -> ShortcutError.LINK_INVALID
            list.withIndex().any { (i, s) -> i != editing && s.name.equals(n, ignoreCase = true) } -> ShortcutError.DUPLICATE_NAME
            editing == null && list.size >= MAX_ITEMS -> ShortcutError.TOO_MANY
            else -> null
        }
    }

    /** Hasil sunting/tambah; daftar tidak berubah bila tidak valid. */
    fun upsert(list: List<AppShortcut>, editing: Int?, name: String, link: String): Pair<List<AppShortcut>, ShortcutError?> {
        validate(list, editing, name, link)?.let { return list to it }
        val item = AppShortcut(name.trim(), link.trim())
        return (if (editing != null && editing in list.indices) list.toMutableList().also { it[editing] = item } else list + item) to null
    }

    fun remove(list: List<AppShortcut>, index: Int): List<AppShortcut> = if (index in list.indices) list.filterIndexed { i, _ -> i != index } else list

    /** Satu pintasan per baris: `nama<TAB>tautan`. Nama/tautan tidak boleh memuat TAB/baris baru (divalidasi oleh regex dan trim; nama dibersihkan di sini). */
    fun encode(list: List<AppShortcut>): String = list.joinToString("\n") { "${it.name.filter { c -> c != '\t' && c != '\n' && c != '\r' }}\t${it.link}" }

    /** null = belum pernah disimpan → bawaan. String kosong = pengguna menghapus semuanya. Baris rusak/tak valid dibuang. */
    fun decode(stored: String?): List<AppShortcut> {
        if (stored == null) return DEFAULTS
        val out = ArrayList<AppShortcut>()
        for (line in stored.split('\n')) {
            val parts = line.split('\t')
            if (parts.size != 2) continue
            val (n, l) = parts
            if (validate(out, null, n, l) == null && out.size < MAX_ITEMS) out += AppShortcut(n.trim(), l.trim())
        }
        return out.map { s -> if (LEGACY[s.name] == s.link) DEFAULTS.first { it.name == s.name } else s }
    }
}
