package id.byremote.tv.controller.ui

/** Pintasan aplikasi (FR-NET-004). Tautan bawaan adalah dugaan umum dan [Belum diverifikasi] terhadap TV nyata (S-03). */
data class AppShortcut(val name: String, val link: String)

enum class ShortcutError { NAME_EMPTY, NAME_TOO_LONG, LINK_EMPTY, LINK_INVALID, DUPLICATE_NAME, TOO_MANY }

object AppShortcuts {
    const val MAX_ITEMS = 24
    const val MAX_NAME = 24
    const val MAX_LINK = 512

    /**
     * Deep link khusus aplikasi: TV membuka APLIKASI yang mengklaimnya. Alamat web biasa (`https://www.netflix.com`) dibuka di browser
     * dan `market://launch?id=` dibalas RemoteError lalu sambungan DIPUTUS oleh TV (uji nyata di TV HKC/Polytron Android 14, Remote Service
     * 7.00). Sumber: panduan deep link komunitas Home Assistant (netflix://, vnd.youtube://, spotify://, https://app.primevideo.com,
     * https://www.disneyplus.com). Vidio TV: tautan belum terverifikasi, tetap web (dapat disunting).
     */
    val DEFAULTS = listOf(
        AppShortcut("YouTube", "vnd.youtube://"),
        AppShortcut("Netflix", "netflix://"),
        AppShortcut("Prime Video", "https://app.primevideo.com"),
        AppShortcut("Disney+ Hotstar", "https://www.disneyplus.com"),
        AppShortcut("Vidio", "https://www.vidio.com"),
        AppShortcut("Spotify", "spotify://"),
        AppShortcut("Play Store", "https://play.google.com/store/apps"),
    )

    /** Tautan cadangan per aplikasi (urut dicoba bila TV menolak yang pertama). Hanya format yang disebut sumber. */
    val ALTERNATIVES: Map<String, List<String>> = mapOf(
        "YouTube" to listOf("vnd.youtube://", "vnd.youtube.launch://", "https://www.youtube.com"),
        "Netflix" to listOf("netflix://", "nflx://www.netflix.com/browse"),
        "Prime Video" to listOf("https://app.primevideo.com"),
        "Disney+ Hotstar" to listOf("https://www.disneyplus.com", "hotstar://"),
        "Spotify" to listOf("spotify://"),
        // Belum terbukti di TV mana pun: https dulu (layanan TV bisa menyerahkannya ke Play Store), lalu skema market (market://launch?id= untuk aplikasi lain ditolak TV).
        "Play Store" to listOf("https://play.google.com/store/apps", "market://details?id=com.android.vending", "market://launch?id=com.android.vending"),
    )

    /** Tautan berikutnya setelah [link] ditolak (melingkar), atau null bila tidak ada alternatif lain. */
    fun nextAlternative(link: String): String? {
        val list = ALTERNATIVES.values.firstOrNull { link in it } ?: return null
        if (list.size < 2) return null
        return list[(list.indexOf(link) + 1) % list.size]
    }

    /** Tautan bawaan versi lama (web, lalu `market://launch`); pintasan yang masih persis begini dipindah ke tautan baru. */
    private val LEGACY: Map<String, Set<String>> = mapOf(
        "YouTube" to setOf("https://www.youtube.com", "market://launch?id=com.google.android.youtube.tv"),
        "Netflix" to setOf("https://www.netflix.com", "market://launch?id=com.netflix.ninja"),
        "Prime Video" to setOf("market://launch?id=com.amazon.amazonvideo.livingroom"),
        "Disney+ Hotstar" to setOf("https://www.hotstar.com", "market://launch?id=in.startv.hotstar.dplus.tv"),
        "Spotify" to setOf("https://open.spotify.com", "market://launch?id=com.spotify.tv.android"),
    )

    /** `skema://sesuatu` tanpa spasi/karakter kontrol. Tidak memeriksa apakah TV menanganinya (tidak ada balasan di protokol). */
    /** Skema yang tidak pernah dikirim ke TV: tautan tempelan pihak ketiga bisa memicu aktivitas sembarang atau membaca berkas di TV. */
    private val BLOCKED_SCHEMES = setOf("javascript", "intent", "file", "content", "data", "vbscript")

    // http(s) wajib punya alamat; skema khusus aplikasi (netflix://, vnd.youtube://) sah tanpa isi setelah "://".
    private val LINK = Regex("""^(?:https?://\S+|(?!https?:)[A-Za-z][A-Za-z0-9+.\-]*://\S*)$""")

    private const val PLAY_DETAILS = "https://play.google.com/store/apps/details?id="
    // Awalan dibatasi ke domain terbalik yang lazim agar alamat web polos (netflix.com, vidio.co.id) tidak disangka nama paket.
    private val PACKAGE = Regex("""^(?:com|id|org|net|tv|io|in|co|de|me|app|air|uk)(?:\.[A-Za-z][A-Za-z0-9_]*){2,}$""")

    // Lolos pola di atas tetapi lazimnya alamat web yang diketik tanpa skema: berakhiran .com/.org, atau "app.nama.tv"/"app.nama.net".
    private val WEB_HOST = Regex("""^(?:.+\.(?:com|org)|app\.[^.]+\.(?:tv|net))$""")

    /** Nama paket Android (mis. `com.netflix.ninja`) diubah menjadi halaman aplikasi itu di Play Store TV; masukan lain tidak diubah. */
    fun normalizeLink(input: String): String = input.trim().let { if (PACKAGE.matches(it) && !WEB_HOST.matches(it)) PLAY_DETAILS + it else it }

    /** true bila [link] membuka halaman satu aplikasi di Play Store (pengguna masih harus menekan OK pada Buka di TV). */
    fun isStorePage(link: String): Boolean = link.startsWith(PLAY_DETAILS)

    /**
     * @param editing indeks yang sedang disunting (dikecualikan dari cek nama kembar), atau null untuk tambah baru.
     * @return null bila valid.
     */
    fun validate(list: List<AppShortcut>, editing: Int?, name: String, link: String): ShortcutError? {
        val n = name.trim(); val l = normalizeLink(link)
        return when {
            n.isEmpty() -> ShortcutError.NAME_EMPTY
            n.length > MAX_NAME -> ShortcutError.NAME_TOO_LONG
            l.isEmpty() -> ShortcutError.LINK_EMPTY
            l.length > MAX_LINK || !LINK.matches(l) || l.substringBefore(':').lowercase() in BLOCKED_SCHEMES -> ShortcutError.LINK_INVALID
            list.withIndex().any { (i, s) -> i != editing && s.name.equals(n, ignoreCase = true) } -> ShortcutError.DUPLICATE_NAME
            editing == null && list.size >= MAX_ITEMS -> ShortcutError.TOO_MANY
            else -> null
        }
    }

    /** Hasil sunting/tambah; daftar tidak berubah bila tidak valid. */
    fun upsert(list: List<AppShortcut>, editing: Int?, name: String, link: String): Pair<List<AppShortcut>, ShortcutError?> {
        validate(list, editing, name, link)?.let { return list to it }
        val item = AppShortcut(name.trim(), normalizeLink(link))
        return (if (editing != null && editing in list.indices) list.toMutableList().also { it[editing] = item } else list + item) to null
    }

    /** Menggeser pintasan di [index] sebanyak [delta] posisi (negatif = naik); di luar batas atau tanpa perubahan mengembalikan daftar yang sama. */
    fun move(list: List<AppShortcut>, index: Int, delta: Int): List<AppShortcut> {
        val to = index + delta
        if (index !in list.indices || to !in list.indices || delta == 0) return list
        return list.toMutableList().also { val item = it.removeAt(index); it.add(to, item) }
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
        val migrated = out.map { s -> if (LEGACY[s.name]?.contains(s.link) == true) DEFAULTS.first { it.name == s.name } else s }
        // Daftar bawaan lama (6 aplikasi, tak diubah pengguna) mendapat Play Store; daftar yang sudah disunting dibiarkan.
        val store = DEFAULTS.last()
        return if (migrated == DEFAULTS.dropLast(1) && migrated.none { it.name == store.name }) migrated + store else migrated
    }
}
